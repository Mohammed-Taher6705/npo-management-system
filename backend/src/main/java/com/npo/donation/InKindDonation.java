package com.npo.donation;

import java.util.List;

import org.bson.Document;

import com.mongodb.client.model.Filters;
import com.npo.common.DatabaseConnection;
import com.npo.user.Donor;

public class InKindDonation extends Donation {
    private String itemName;
    private int quantity;
    private double estimatedValue;

    public InKindDonation() {
        type = "IN_KIND";
    }

    public InKindDonation(Donor donor, String itemName, int quantity, double estimatedValue) {
        super(donor, "IN_KIND");
        this.status = "RECEIVED";             // items are handed over when they are recorded
        this.itemName = itemName;
        this.quantity = quantity;
        this.estimatedValue = estimatedValue;
    }

    @Override
    public double getAmount() {
        return estimatedValue;
    }

    @Override
    public void create() {
        super.create();
        Document data = new Document("itemName", itemName)
                .append("quantity", quantity)
                .append("estimatedValue", estimatedValue);
        DatabaseConnection.getInstance().update("donations", id, data);

        refreshDonorTotal();                  // items count as soon as they are received
        announceReceived();
    }

    @Override
    protected List<String> manualStatuses() {
        return List.of("PENDING", "RECEIVED", "CANCELLED");
    }

    @Override
    public void changeStatus(String newStatus) {
        if (!"RECEIVED".equals(newStatus)) {
            requireNotDistributed();
        }
        super.changeStatus(newStatus);
    }

    @Override
    public void delete() {
        requireNotDistributed();
        super.delete();
    }

    // items already given to beneficiaries must keep their donation record
    private void requireNotDistributed() {
        if (!DatabaseConnection.getInstance().select("distributions", Filters.eq("donationId", id)).isEmpty()) {
            throw new IllegalStateException("Items of this donation were already distributed to beneficiaries");
        }
    }

    @Override
    public InKindDonation read(String id) {
        if (super.read(id) == null) {
            return null;
        }
        Document doc = DatabaseConnection.getInstance().selectById("donations", id);
        itemName = doc.getString("itemName");
        quantity = doc.getInteger("quantity");
        estimatedValue = doc.getDouble("estimatedValue");
        return this;
    }

    public String getItemName() { return itemName; }
    public int getQuantity() { return quantity; }
}
