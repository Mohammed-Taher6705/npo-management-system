package com.npo.integration;

import java.util.Date;
import java.util.Map;

import org.bson.Document;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.mongodb.client.model.Filters;
import com.npo.command.AssignVolunteer;
import com.npo.command.DeleteUser;
import com.npo.common.DatabaseConnection;
import com.npo.document.TaxDocument;
import com.npo.donation.InKindDonation;
import com.npo.donation.InKindDonationCreator;
import com.npo.donation.MoneyDonation;
import com.npo.event.Event;
import com.npo.lookup.ItemCategory;
import com.npo.lookup.Skill;
import com.npo.payment.ExternalPaymentGateway;
import com.npo.payment.IPaymentMethod;
import com.npo.payment.OnlinePayment;
import com.npo.payment.PaymentGatewayAdapter;
import com.npo.payment.SavedPayment;
import com.npo.user.Donor;
import com.npo.user.Volunteer;
import com.npo.volunteer.VolunteerTask;

import static org.junit.jupiter.api.Assertions.*;

/** Rules that involve more than one module. Needs MongoDB. */
class ReleaseRulesTest {

    private final DatabaseConnection db = DatabaseConnection.getInstance();
    private final String tag = "rules" + System.nanoTime();
    private final Date day = new Date(1_900_000_000_000L);
    private Donor donor;
    private Volunteer volunteer;
    private Skill skill;

    @BeforeEach
    void setUp() {
        donor = new Donor(tag, tag + "-d@test.org", "0100", "secret", "EMAIL", "INDIVIDUAL");
        donor.create();
        volunteer = new Volunteer(tag, tag + "-v@test.org", "0100", "secret", "EMAIL", "Weekends");
        volunteer.create();
        skill = new Skill(tag, "Beginner");
        skill.create();
    }

    @AfterEach
    void cleanUp() {
        db.getCollection("donations").deleteMany(Filters.eq("donorId", donor.getId()));
        db.getCollection("volunteerTasks").deleteMany(Filters.eq("title", tag));
        db.getCollection("events").deleteMany(Filters.eq("title", tag));
        db.getCollection("notifications").deleteMany(Filters.or(
                Filters.in("recipientId", donor.getId(), volunteer.getId()), Filters.regex("content", tag)));
        db.delete("skills", skill.getId());
        db.delete("users", donor.getId());
        db.delete("users", volunteer.getId());
    }

    private MoneyDonation paid(double amount, String currency, IPaymentMethod method) {
        MoneyDonation d = new MoneyDonation(donor, amount, currency);
        d.create();
        d.setPaymentMethod(method);
        assertTrue(d.processPayment());
        return new MoneyDonation().read(d.getId());
    }

    @Test
    void passwordsAreSavedAsAHash() {
        String saved = db.selectById("users", donor.getId()).getString("password");
        assertFalse(saved.contains("secret"));
        assertTrue(new Donor().login(tag + "-d@test.org", "secret"));
        assertFalse(new Donor().login(tag + "-d@test.org", saved));
        assertTrue(new Donor().read(donor.getId()).changePassword("secret", "other"));
        assertTrue(new Donor().login(tag + "-d@test.org", "other"));
    }

    @Test
    void accountsWithAnOldTextPasswordAreUpgradedAtLogin() {
        db.update("users", donor.getId(), new Document("password", "old text"));
        assertTrue(new Donor().login(tag + "-d@test.org", "old text"));
        assertNotEquals("old text", db.selectById("users", donor.getId()).getString("password"));
        assertTrue(new Donor().login(tag + "-d@test.org", "old text"));
    }

    @Test
    void cancellingAPaidDonationRefundsItTheWayItWasPaid() {
        for (IPaymentMethod method : new IPaymentMethod[] {new OnlinePayment("Card Holder"),
                new PaymentGatewayAdapter(new ExternalPaymentGateway(), "a@b.org")}) {
            MoneyDonation d = paid(50, "EGP", method);
            d.changeStatus("CANCELLED");
            assertNotNull(db.selectById("donations", d.getId()).getDate("refundedAt"));
        }
        assertEquals(0, new Donor().read(donor.getId()).getTotalDonated());
        // without the transaction reference there is nothing to refund
        assertFalse(SavedPayment.restore("OnlinePayment", Map.of("cardHolder", "x")).refund(10));
        assertNull(SavedPayment.restore("CashPayment", null));
    }

    @Test
    void currenciesAreNeverAddedTogether() {
        paid(100, "EGP", new OnlinePayment("x"));
        paid(10, "USD", new OnlinePayment("x"));
        Donor saved = new Donor().read(donor.getId());
        assertEquals(Map.of("EGP", 100.0, "USD", 10.0), saved.getTotals());
        assertEquals(100, saved.getTotalDonated());
        String tax = new TaxDocument(saved).generate();
        assertTrue(tax.contains("Total deductible: 100.0 EGP") && tax.contains("Total deductible: 10.0 USD"));
    }

    @Test
    void undoingADeletedDonorCountsTheDonationsAgain() {
        MoneyDonation d = paid(100, "EGP", new OnlinePayment("x"));
        DeleteUser command = new DeleteUser(new Donor().read(donor.getId()));
        command.execute();
        new MoneyDonation().read(d.getId()).changeStatus("CANCELLED");
        command.undo();
        assertEquals(0, new Donor().read(donor.getId()).getTotalDonated());
    }

    @Test
    void aTaskCanBelongToAnEventAndNeedASkill() {
        Event event = new Event(tag, "WORKSHOP", day, "Hall", 5);
        event.create();
        VolunteerTask task = new VolunteerTask(tag, day, "Hall");
        task.setEvent(event);
        task.setRequiredSkill(skill);
        task.create();
        VolunteerTask saved = new VolunteerTask().read(task.getId());
        assertEquals(event.getId(), saved.getEvent().getId());

        assertThrows(IllegalStateException.class, () -> new AssignVolunteer(saved, volunteer).execute());
        volunteer.addSkill(skill);
        new AssignVolunteer(saved, volunteer).execute();
        assertEquals(1, new VolunteerTask().read(task.getId()).getAssignees().size());

        // now busy that day
        Volunteer busy = new Volunteer().read(volunteer.getId());
        assertThrows(IllegalStateException.class, () -> busy.addUnavailableDate(day));
    }

    @Test
    void inKindDonationsKeepTheirCategory() {
        ItemCategory category = new ItemCategory(tag, "box");
        category.create();
        String id = new InKindDonationCreator("Rice", 2, 10, category).registerDonation(donor).getId();
        assertEquals(tag, new InKindDonation().read(id).getCategory().getName());
        category.delete();
        assertNull(new InKindDonation().read(id).getCategory());       // deleted from the lookup table
    }
}
