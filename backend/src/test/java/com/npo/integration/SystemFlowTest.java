package com.npo.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.mongodb.client.model.Filters;
import com.npo.beneficiary.Need;
import com.npo.common.DatabaseConnection;
import com.npo.distribution.DistributionService;
import com.npo.donation.Donation;
import com.npo.donation.InKindDonation;
import com.npo.donation.InKindDonationCreator;
import com.npo.donation.MoneyDonationCreator;
import com.npo.facade.NpoFacade;
import com.npo.facade.NpoFacade.DonationResult;
import com.npo.lookup.NeedCategory;
import com.npo.payment.CashPayment;
import com.npo.user.Admin;
import com.npo.user.Beneficiary;
import com.npo.user.Donor;
import com.npo.user.Volunteer;

/**
 * End-to-end checks: the modules working together on the real database
 * (users, donations, needs, distribution, facade reports).
 * Needs MongoDB running. Everything a test creates is deleted again in cleanUp().
 */
class SystemFlowTest {

    private final DatabaseConnection db = DatabaseConnection.getInstance();
    private final NpoFacade facade = new NpoFacade();
    private final DistributionService distributionService = new DistributionService();

    // unique names and emails, so a run never collides with real or seed data
    private final String tag = "flow" + System.nanoTime();

    private Admin admin;
    private Donor donor;
    private Beneficiary beneficiary;
    private NeedCategory category;
    private final List<String> donationIds = new ArrayList<>();

    @BeforeEach
    void setUp() {
        admin = new Admin("Flow Admin", tag + "-admin@test.org", "0100", "secret1", "EMAIL");
        admin.create();
        donor = new Donor("Donor " + tag, tag + "-donor@test.org", "0100", "secret2", "EMAIL", "INDIVIDUAL");
        donor.create();
        beneficiary = new Beneficiary("Family " + tag, tag + "-family@test.org", "0100", "secret3", "SMS", "Cairo", 4);
        beneficiary.create();
        category = new NeedCategory("Food " + tag, "test category");
        category.create();
    }

    @AfterEach
    void cleanUp() {
        for (String id : donationIds) {
            db.getCollection("distributions").deleteMany(Filters.eq("donationId", id));
            db.delete("donations", id);
        }
        // setUp() stopped early if one of these is missing
        if (admin == null || donor == null || beneficiary == null || category == null) {
            if (beneficiary != null) beneficiary.delete();
            if (donor != null) donor.delete();
            if (admin != null) admin.delete();
            return;
        }
        for (Need need : beneficiary.getNeeds()) {
            db.delete("needs", need.getId());
        }
        // donations and urgent needs notify every admin in the database, so remove those messages too
        db.getCollection("notifications").deleteMany(Filters.or(
                Filters.in("recipientId", admin.getId(), donor.getId(), beneficiary.getId()),
                Filters.regex("content", tag)));
        category.delete();
        beneficiary.delete();
        donor.delete();
        admin.delete();
    }

    @Test
    void adminLoginNeedsTheRightPasswordAndTheAdminRole() {
        String email = tag + "-admin@test.org";

        assertTrue(new Admin().login(email, "secret1"));
        assertFalse(new Admin().login(email, "wrong"));
        // right email and password, but logging in as a donor
        assertFalse(new Donor().login(email, "secret1"));
    }

    @Test
    void cashDonationThroughTheFacadeIsCompletedWithAReceipt() {
        DonationResult result = facade.makeDonation(
                donor, new MoneyDonationCreator(500, "EGP"), new CashPayment("Flow Admin"));
        donationIds.add(result.donationId());

        assertEquals("COMPLETED", result.status());
        assertNotNull(result.receipt());
        assertEquals(500, new Donor().read(donor.getId()).getTotalDonated());
        // Observer: the admin was told about the donation
        assertFalse(db.select("notifications", Filters.eq("recipientId", admin.getId())).isEmpty());
    }

    @Test
    void distributingAReceivedDonationFulfilsTheNeedAndRaisesTheImpactReport() {
        Need need = new Need(category, "HIGH");
        need.create();
        beneficiary.addNeed(need);

        DonationResult result = facade.makeDonation(donor, new InKindDonationCreator("Rice bag", 10, 800), null);
        donationIds.add(result.donationId());
        Donation riceBags = new InKindDonation().read(result.donationId());
        riceBags.setStatus("RECEIVED");
        riceBags.edit();

        Map<String, Object> before = facade.getImpactReport();
        distributionService.distribute(beneficiary.getId(), need.getId(), result.donationId(), 4);
        Map<String, Object> after = facade.getImpactReport();

        assertEquals("FULFILLED", db.selectById("needs", need.getId()).getString("status"));
        assertEquals(6, distributionService.getAvailableQuantity(result.donationId()));
        assertEquals(number(before, "fulfilledNeeds") + 1, number(after, "fulfilledNeeds"));
        assertEquals(number(before, "totalItemsDistributed") + 4, number(after, "totalItemsDistributed"));
        assertEquals(number(before, "totalDistributions") + 1, number(after, "totalDistributions"));
    }

    @Test
    void dashboardCountsANewVolunteer() {
        long volunteersBefore = number(facade.getDashboardStats(), "totalVolunteers");
        long usersBefore = number(facade.getDashboardStats(), "totalUsers");

        Volunteer volunteer = new Volunteer("Flow Helper", tag + "-helper@test.org", "0100", "secret4", "EMAIL", "Weekends");
        volunteer.create();
        try {
            assertEquals(volunteersBefore + 1, number(facade.getDashboardStats(), "totalVolunteers"));
            assertEquals(usersBefore + 1, number(facade.getDashboardStats(), "totalUsers"));
        } finally {
            volunteer.delete();
        }
    }

    private static long number(Map<String, Object> report, String key) {
        return ((Number) report.get(key)).longValue();
    }
}
