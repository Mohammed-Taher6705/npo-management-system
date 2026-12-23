package com.npo.distribution;

import java.util.List;

import org.springframework.stereotype.Service;
import org.bson.Document;
import org.bson.types.ObjectId;

import com.mongodb.client.model.Filters;
import com.npo.common.DatabaseConnection;


@Service
public class DistributionService {

    private final DatabaseConnection db =
            DatabaseConnection.getInstance();

    public synchronized Distribution distribute(
            String beneficiaryId,
            String needId,
            String donationId,
            int quantity) {

        beneficiaryId = normalizeId(beneficiaryId);
        needId = normalizeId(needId);
        donationId = normalizeId(donationId);

        if (quantity <= 0) {
            throw new IllegalArgumentException(
                    "Quantity must be greater than zero");
        }

        // 1. Validate beneficiary
        Document beneficiary =
                db.selectById("users", beneficiaryId);

        if (beneficiary == null ||
                !"BENEFICIARY".equals(beneficiary.getString("role"))) {
            throw new IllegalArgumentException(
                    "Beneficiary not found");
        }

        // 2. Validate need ownership
        List<String> needIds =
                beneficiary.getList("needIds", String.class);

        if (needIds == null || !needIds.contains(needId)) {
            throw new IllegalArgumentException(
                    "Need does not belong to this beneficiary");
        }

        // 3. Validate need status
        Document need = db.selectById("needs", needId);

        if (need == null) {
            throw new IllegalArgumentException("Need not found");
        }

        if (!"OPEN".equals(need.getString("status"))) {
            throw new IllegalStateException(
                    "Need is not open");
        }

        if (!db.select("distributions",
                Filters.eq("needId", needId)).isEmpty()) {
            throw new IllegalStateException(
                    "Need already has a distribution");
        }

        // 4. Validate donation
        Document donation =
                db.selectById("donations", donationId);

        if (donation == null) {
            throw new IllegalArgumentException(
                    "Donation not found");
        }

        if (!"IN_KIND".equals(donation.getString("type"))) {
            throw new IllegalArgumentException(
                    "Only in-kind donations can be distributed");
        }

        if (!"RECEIVED".equals(donation.getString("status"))) {
            throw new IllegalStateException(
                    "Donation must be received before distribution");
        }

        // 5. Check available stock
        long available = getAvailableQuantity(donationId);

        if (quantity > available) {
            throw new IllegalStateException(
                    "Insufficient available quantity");
        }

        // 6. Create distribution
        Distribution distribution = new Distribution(
                beneficiaryId,
                needId,
                donationId,
                donation.getString("itemName"),
                quantity
        );

        distribution.create();

        // 7. Mark need as fulfilled
        boolean updated;

        try {
            updated = db.getCollection("needs")
                    .updateOne(
                            Filters.and(
                                    Filters.eq("_id", new ObjectId(needId)),
                                    Filters.eq("status", "OPEN")
                            ),
                            new Document("$set",
                                    new Document("status", "FULFILLED"))
                    ).getModifiedCount() == 1;
        } catch (RuntimeException e) {
            // The write outcome may be uncertain.
            // Keep the record for reconciliation.
            throw new IllegalStateException(
                    "Distribution saved; need status requires verification",
                    e);
        }

        if (!updated) {
            db.delete("distributions", distribution.getId());

            throw new IllegalStateException(
                    "Could not fulfill need");
        }

        return distribution;
    }

    /** Reverses distribute(): the record goes (so the stock comes back) and the need is open again. */
    public synchronized void cancel(String distributionId) {

        Distribution distribution = new Distribution().read(distributionId);

        if (distribution == null) {
            throw new IllegalStateException("The distribution no longer exists");
        }

        db.delete("distributions", distributionId);
        db.update("needs", distribution.getNeedId(), new Document("status", "OPEN"));
    }

    public long getAvailableQuantity(String donationId) {

        donationId = normalizeId(donationId);

        Document donation =
                db.selectById("donations", donationId);

        if (donation == null ||
                !"IN_KIND".equals(donation.getString("type"))) {
            throw new IllegalArgumentException(
                    "In-kind donation not found");
        }

        long totalQuantity = donation.getInteger("quantity");
        long distributedQuantity = 0;

        List<Document> distributions = db.select(
                "distributions",
                Filters.eq("donationId", donationId)
        );

        for (Document distribution : distributions) {
            distributedQuantity +=
                    distribution.getInteger("quantity");
        }

        return totalQuantity - distributedQuantity;
    }

    private void validateId(String id) {

        if (id == null || !ObjectId.isValid(id)) {
            throw new IllegalArgumentException("Invalid ID");
        }
    }
    private String normalizeId(String id) {
        validateId(id);
        return new ObjectId(id).toHexString();
    }
}