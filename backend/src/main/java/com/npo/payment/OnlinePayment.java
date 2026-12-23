package com.npo.payment;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Concrete Strategy: online card payment.
 * Phase 1 simulates the gateway: it accepts the payment and generates a transaction id.
 * Never store real card numbers; a real gateway (Phase 2) would return the transaction id.
 */
public class OnlinePayment implements IPaymentMethod {

    private String cardHolder;
    private String transactionId;

    public OnlinePayment(String cardHolder) {
        this.cardHolder = cardHolder;
    }

    /** An earlier payment, loaded again so it can be refunded. */
    OnlinePayment(String cardHolder, String transactionId) {
        this(cardHolder);
        this.transactionId = transactionId;
    }

    @Override
    public boolean pay(double amount) {
        if (!validate() || amount <= 0) {
            return false;
        }
        transactionId = "TX-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        return true;
    }

    @Override
    public boolean refund(double amount) {
        return validate() && amount > 0 && transactionId != null;   // only paid transactions can be refunded
    }

    @Override
    public boolean validate() {
        return cardHolder != null && !cardHolder.trim().isEmpty();
    }

    @Override
    public Map<String, String> getDetails() {
        Map<String, String> details = new HashMap<>();
        details.put("cardHolder", cardHolder);
        details.put("transactionId", transactionId);           // null when the payment was declined
        return details;
    }

    public String getCardHolder() { return cardHolder; }
    public String getTransactionId() { return transactionId; }
}
