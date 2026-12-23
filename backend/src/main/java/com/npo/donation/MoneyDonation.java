package com.npo.donation;

import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;

import org.bson.Document;

import com.npo.common.DatabaseConnection;
import com.npo.payment.IPaymentMethod;
import com.npo.payment.SavedPayment;
import com.npo.user.Donor;

public class MoneyDonation extends Donation {
    private double amount;
    private String currency;
    private IPaymentMethod paymentMethod;     // Strategy pattern: the context holds the strategy

    public MoneyDonation() {
        type = "MONEY";
    }

    public MoneyDonation(Donor donor, double amount, String currency) {
        super(donor, "MONEY");
        this.amount = amount;
        this.currency = currency;
    }

    @Override
    public double getAmount() {
        return amount;
    }

    @Override
    public void create() {
        super.create();
        Document data = new Document("amount", amount)
                .append("currency", currency);
        DatabaseConnection.getInstance().update("donations", id, data);
    }

    @Override
    public MoneyDonation read(String id) {
        if (super.read(id) == null) {
            return null;
        }
        Document doc = DatabaseConnection.getInstance().selectById("donations", id);
        amount = doc.getDouble("amount");
        currency = doc.getString("currency");
        paymentMethod = SavedPayment.restore(
                doc.getString("paymentMethod"), doc.get("paymentDetails", Document.class));
        return this;
    }

    public void setPaymentMethod(IPaymentMethod paymentMethod) {
        this.paymentMethod = paymentMethod;
    }

    // uses the chosen payment strategy, then saves the result
    public boolean processPayment() {
        if (!"PENDING".equals(status) && !"FAILED".equals(status)) {
            throw new IllegalStateException("This donation is " + status + " and cannot be paid");
        }
        if (donor.getId() == null) {
            throw new IllegalStateException("The donor's account no longer exists");
        }

        boolean paid = paymentMethod.pay(amount);
        status = paid ? "COMPLETED" : "FAILED";
        edit();
        Document data = new Document("paymentMethod", paymentMethod.getClass().getSimpleName())
                .append("paymentDetails", new Document(new LinkedHashMap<>(paymentMethod.getDetails())));
        DatabaseConnection.getInstance().update("donations", id, data);

        if (paid) {
            refreshDonorTotal();               // count it only when the money is actually paid
            announceReceived();
        }
        return paid;
    }

    // COMPLETED is missing on purpose: only processPayment() may set it
    @Override
    protected List<String> manualStatuses() {
        return List.of("PENDING", "FAILED", "CANCELLED");
    }

    // A paid donation can only be cancelled, and a cancelled one stays cancelled:
    // going back to PENDING would let the same donation be charged a second time.
    @Override
    public void changeStatus(String newStatus) {
        if (!newStatus.equals(status)) {
            if ("CANCELLED".equals(status)) {
                throw new IllegalStateException("A cancelled money donation cannot be reopened; record a new one");
            }
            if ("COMPLETED".equals(status) && !"CANCELLED".equals(newStatus)) {
                throw new IllegalStateException("A paid donation can only be cancelled");
            }
        }
        boolean refund = "COMPLETED".equals(status) && "CANCELLED".equals(newStatus) && paymentMethod != null;
        if (refund && !paymentMethod.refund(amount)) {          // Strategy: refunded the way it was paid
            throw new IllegalStateException("The payment could not be refunded, so the donation stays COMPLETED");
        }
        super.changeStatus(newStatus);
        if (refund) {
            DatabaseConnection.getInstance().update("donations", id, new Document("refundedAt", new Date()));
        }
    }

    @Override
    public String getCurrency() { return currency; }
}
