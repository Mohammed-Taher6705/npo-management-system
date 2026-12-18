package com.npo.payment;

/**
 * Adapter pattern: the Adaptee.
 * A fake third-party payment gateway. It has its own interface that does NOT match
 * IPaymentMethod: different method names, amounts in cents (long), and it returns a
 * transaction reference instead of true/false. We treat it as a library we cannot change.
 */
public class ExternalPaymentGateway {

    private static int lastRef = 1000;     // fake reference numbers

    /** Checks that the gateway account exists (here: any email-looking value). */
    public boolean isAccountValid(String accountEmail) {
        return accountEmail != null && accountEmail.contains("@");
    }

    /** Charges the account. Returns a transaction reference, or null if it was declined. */
    public String makeTransaction(String accountEmail, long amountInCents) {
        if (!isAccountValid(accountEmail) || amountInCents <= 0) {
            return null;
        }
        lastRef++;
        return "GW-" + lastRef;
    }

    /** Sends money back for an earlier transaction. */
    public boolean reverseTransaction(String transactionRef, long amountInCents) {
        return transactionRef != null && amountInCents > 0;
    }
}
