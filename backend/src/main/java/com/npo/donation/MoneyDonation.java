package com.npo.donation;

import java.util.List;

import org.bson.Document;

import com.npo.common.DatabaseConnection;
import com.npo.payment.IPaymentMethod;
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
        Document data = new Document("paymentMethod", paymentMethod.getClass().getSimpleName());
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

    public String getCurrency() { return currency; }
}
