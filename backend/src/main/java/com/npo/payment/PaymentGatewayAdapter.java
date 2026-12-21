package com.npo.payment;

/**
 * Adapter pattern: the Adapter.
 * Implements our Target interface (IPaymentMethod) and wraps the Adaptee
 * (ExternalPaymentGateway), translating each call into the gateway's own interface.
 * The Client (MoneyDonation) uses it like any other payment method.
 */
public class PaymentGatewayAdapter implements IPaymentMethod {

    private ExternalPaymentGateway gateway;    // the wrapped adaptee
    private String accountEmail;
    private String transactionRef;             // set after a successful payment

    public PaymentGatewayAdapter(ExternalPaymentGateway gateway, String accountEmail) {
        this.gateway = gateway;
        this.accountEmail = accountEmail;
    }

    @Override
    public boolean pay(double amount) {
        transactionRef = gateway.makeTransaction(accountEmail, toCents(amount));
        return transactionRef != null;
    }

    @Override
    public boolean refund(double amount) {
        return gateway.reverseTransaction(transactionRef, toCents(amount));
    }

    @Override
    public boolean validate() {
        return gateway.isAccountValid(accountEmail);
    }

    // our system uses double amounts, the gateway uses cents
    private long toCents(double amount) {
        return Math.round(amount * 100);     // a cast would cut 19.99 down to 1998 cents
    }

    public String getAccountEmail() { return accountEmail; }
    public String getTransactionRef() { return transactionRef; }
}
