package com.npo.facade;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.HashSet;
import java.util.Set;

import org.bson.Document;
import org.springframework.stereotype.Service;

import com.mongodb.client.model.Filters;
import com.npo.common.DatabaseConnection;
import com.npo.donation.Donation;
import com.npo.donation.DonationCreator;
import com.npo.donation.MoneyDonation;
import com.npo.document.DonationReceipt;
import com.npo.payment.IPaymentMethod;
import com.npo.user.Donor;

/**
 * Facade Pattern:
 * Provides a simplified interface to the NPO subsystems.
 */
@Service
public class NpoFacade {

    private final DatabaseConnection db =
            DatabaseConnection.getInstance();

    public record DonationResult(
            String donationId,
            String status,
            String receipt
    ) {}

    // =========================================================
    // 1. Donation Management
    // =========================================================

    public DonationResult makeDonation(
            Donor donor,
            DonationCreator creator,
            IPaymentMethod payment) {

        // Factory Method
        Donation donation = creator.registerDonation(donor);

        // Strategy / Adapter
        if (donation instanceof MoneyDonation money
                && payment != null) {

            money.setPaymentMethod(payment);
            money.processPayment();
        }

        // Template Method
        String receipt = null;

        if (!(donation instanceof MoneyDonation)
                || "COMPLETED".equals(donation.getStatus())) {

            receipt = new DonationReceipt(donation).generate();
        }

        return new DonationResult(
                donation.getId(),
                donation.getStatus(),
                receipt
        );
    }

    // =========================================================
    // 2. Dashboard Statistics
    // =========================================================

    public Map<String, Object> getDashboardStats() {

        Map<String, Object> stats = new LinkedHashMap<>();

        stats.put("totalUsers",
                db.getCollection("users").countDocuments());

        stats.put("totalDonors",
                db.getCollection("users")
                        .countDocuments(Filters.eq("role", "DONOR")));

        stats.put("totalVolunteers",
                db.getCollection("users")
                        .countDocuments(Filters.eq("role", "VOLUNTEER")));

        stats.put("totalBeneficiaries",
                db.getCollection("users")
                        .countDocuments(Filters.eq("role", "BENEFICIARY")));

        stats.put("totalDonations",
                db.getCollection("donations").countDocuments());

        stats.put("moneyDonations",
                db.getCollection("donations")
                        .countDocuments(Filters.eq("type", "MONEY")));

        stats.put("inKindDonations",
                db.getCollection("donations")
                        .countDocuments(Filters.eq("type", "IN_KIND")));

        stats.put("totalEvents",
                db.getCollection("events").countDocuments());

        stats.put("totalNeeds",
                db.getCollection("needs").countDocuments());

        stats.put("fulfilledNeeds",
                db.getCollection("needs")
                        .countDocuments(Filters.eq("status", "FULFILLED")));

        stats.put("openNeeds",
                db.getCollection("needs")
                        .countDocuments(Filters.eq("status", "OPEN")));

        stats.put("totalDistributions",
                db.getCollection("distributions").countDocuments());

        return stats;
    }

    // =========================================================
    // 3. Impact Report
    // =========================================================

    public Map<String, Object> getImpactReport() {

        Map<String, Object> report = new LinkedHashMap<>();

        long totalNeeds = db.getCollection("needs")
                .countDocuments();

        long fulfilledNeeds = db.getCollection("needs")
                .countDocuments(Filters.eq("status", "FULFILLED"));

        long openNeeds = db.getCollection("needs")
                .countDocuments(Filters.eq("status", "OPEN"));

        // Calculate the percentage of fulfilled needs
        double fulfillmentRate = totalNeeds == 0
                ? 0.0
                : (fulfilledNeeds * 100.0) / totalNeeds;

        long totalItemsDistributed = 0;
        long totalDistributions = 0;

        // Prevent counting the same beneficiary more than once
        Set<String> familiesServed = new HashSet<>();

        for (Document distribution :
                db.getCollection("distributions").find()) {

            totalDistributions++;

            Number quantity =
                    distribution.get("quantity", Number.class);

            if (quantity != null) {
                totalItemsDistributed += quantity.longValue();
            }

            String beneficiaryId =
                    distribution.getString("beneficiaryId");

            if (beneficiaryId != null) {
                familiesServed.add(beneficiaryId);
            }
        }

        report.put("totalNeeds", totalNeeds);

        report.put("fulfilledNeeds", fulfilledNeeds);

        report.put("openNeeds", openNeeds);

        report.put("fulfillmentRate",
                Math.round(fulfillmentRate * 100.0) / 100.0);

        report.put("totalItemsDistributed",
                totalItemsDistributed);

        report.put("totalDistributions",
                totalDistributions);

        report.put("familiesServed",
                familiesServed.size());

        return report;
    }
}