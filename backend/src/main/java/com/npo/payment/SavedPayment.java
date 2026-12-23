package com.npo.payment;

import java.util.Map;

/** Builds the payment method of a saved donation again, so the money can be refunded the same way. */
public final class SavedPayment {

    private SavedPayment() {
    }

    /** Returns null when the donation was not paid, or was paid before these details were saved. */
    public static IPaymentMethod restore(String method, Map<String, ?> details) {
        if (method == null || details == null) {
            return null;
        }
        switch (method) {
            case "CashPayment":
                return new CashPayment(text(details, "receivedBy"));
            case "CheckPayment":
                return new CheckPayment(text(details, "checkNo"), text(details, "bankName"));
            case "OnlinePayment":
                return new OnlinePayment(text(details, "cardHolder"), text(details, "transactionId"));
            case "PaymentGatewayAdapter":
                return new PaymentGatewayAdapter(new ExternalPaymentGateway(),
                        text(details, "accountEmail"), text(details, "transactionRef"));
            default:
                return null;
        }
    }

    private static String text(Map<String, ?> details, String key) {
        Object value = details.get(key);
        return value == null ? null : value.toString();
    }
}
