package com.npo.donation;

import java.util.List;

import org.bson.Document;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import com.mongodb.client.model.Filters;
import com.npo.common.DatabaseConnection;
import com.npo.facade.NpoFacade;
import com.npo.payment.CashPayment;
import com.npo.user.Donor;
import com.npo.user.Volunteer;

import static org.junit.jupiter.api.Assertions.*;

/** Payment, status and donor-total rules. Needs MongoDB; everything created is deleted again. */
class DonationRulesTest {

    private final DatabaseConnection db = DatabaseConnection.getInstance();
    private final String tag = "rules" + System.nanoTime();
    private Donor donor;

    @BeforeEach
    void setUp() {
        donor = new Donor(tag, tag + "@test.org", "0100", "secret", "EMAIL", "INDIVIDUAL");
        donor.create();
    }

    @AfterEach
    void cleanUp() {
        for (Document d : db.select("donations", Filters.eq("donorId", donor.getId()))) {
            String id = d.getObjectId("_id").toHexString();
            db.getCollection("distributions").deleteMany(Filters.eq("donationId", id));
            db.delete("donations", id);
        }
        // the donor and every admin in the database were notified
        db.getCollection("notifications").deleteMany(Filters.or(
                Filters.eq("recipientId", donor.getId()), Filters.regex("content", tag)));
        donor.delete();
    }

    private double savedTotal() {
        return new Donor().read(donor.getId()).getTotalDonated();
    }

    private MoneyDonation paidDonation(double amount) {
        MoneyDonation d = (MoneyDonation) new MoneyDonationCreator(amount, "EGP").registerDonation(donor);
        d.setPaymentMethod(new CashPayment("Admin"));
        assertTrue(d.processPayment());
        return d;
    }

    @Test
    void aDonationIsPaidOnlyOnce() {
        MoneyDonation d = paidDonation(100);
        assertThrows(IllegalStateException.class, d::processPayment);
        assertEquals(100, savedTotal());
    }

    @Test
    void aDeclinedPaymentCanBeTriedAgain() {
        MoneyDonation d = (MoneyDonation) new MoneyDonationCreator(80, "EGP").registerDonation(donor);
        d.setPaymentMethod(new CashPayment(""));          // invalid: declined
        assertFalse(d.processPayment());
        assertEquals(0, savedTotal());
        d.setPaymentMethod(new CashPayment("Admin"));
        assertTrue(d.processPayment());
        assertEquals(80, savedTotal());
    }

    @Test
    void aPaidDonationCannotBeReopenedAndChargedAgain() {
        MoneyDonation d = paidDonation(100);
        assertThrows(IllegalStateException.class, () -> d.changeStatus("PENDING"));
        assertThrows(IllegalStateException.class, () -> d.changeStatus("FAILED"));
        d.changeStatus("CANCELLED");
        assertThrows(IllegalStateException.class, () -> d.changeStatus("PENDING"));
        assertThrows(IllegalStateException.class, d::processPayment);
        assertEquals(0, savedTotal());
    }

    @Test
    void onlyADonorCanHaveDonationDocuments() {
        Volunteer v = new Volunteer(tag + "v", tag + "v@test.org", "0100", "secret", "EMAIL", "Weekends");
        v.create();
        try {
            DonationController controller = new DonationController(new NpoFacade());
            assertThrows(ResponseStatusException.class, () -> controller.taxDocument(v.getId()));
        } finally {
            v.delete();
        }
    }

    @Test
    void moneyCannotBeCompletedByHand() {
        Donation d = new MoneyDonationCreator(70, "EGP").registerDonation(donor);
        assertThrows(IllegalStateException.class, () -> d.changeStatus("COMPLETED"));
        assertThrows(IllegalStateException.class, () -> d.changeStatus("BANANA"));
        assertEquals("PENDING", new MoneyDonation().read(d.getId()).getStatus());
    }

    @Test
    void cancellingOrDeletingLowersTheTotal() {
        MoneyDonation first = paidDonation(100);
        MoneyDonation second = paidDonation(40);
        first.changeStatus("CANCELLED");
        assertEquals(40, savedTotal());
        second.delete();
        assertEquals(0, savedTotal());
    }

    @Test
    void inKindDonationIsReceivedAtOnce() {
        Donation d = new InKindDonationCreator("Rice", 10, 200).registerDonation(donor);
        assertEquals("RECEIVED", new InKindDonation().read(d.getId()).getStatus());
        assertEquals(200, savedTotal());
    }

    @Test
    void distributedItemsKeepTheirDonation() {
        Donation d = new InKindDonationCreator("Rice", 10, 200).registerDonation(donor);
        db.insert("distributions", new Document("donationId", d.getId()).append("quantity", 4));

        for (String status : List.of("PENDING", "CANCELLED")) {
            assertThrows(IllegalStateException.class, () -> d.changeStatus(status));
        }
        assertThrows(IllegalStateException.class, d::delete);
        assertNotNull(db.selectById("donations", d.getId()));
    }
}
