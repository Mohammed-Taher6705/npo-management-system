package com.npo.payment;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Adapter tests that do not need MongoDB. */
class PaymentAdapterTest {

    private static IPaymentMethod gateway(String email) {
        return new PaymentGatewayAdapter(new ExternalPaymentGateway(), email);
    }

    @Test
    void adapterIsUsedAsANormalPaymentMethod() {
        IPaymentMethod payment = gateway("donor@mail.com");   // client only sees the target interface
        assertTrue(payment.validate());
        assertTrue(payment.pay(100));
    }

    @Test
    void successfulPaymentGetsAGatewayReference() {
        PaymentGatewayAdapter adapter = new PaymentGatewayAdapter(new ExternalPaymentGateway(), "donor@mail.com");
        assertNull(adapter.getTransactionRef());
        adapter.pay(50.5);
        assertTrue(adapter.getTransactionRef().startsWith("GW-"));
    }

    @Test
    void invalidAccountIsDeclined() {
        IPaymentMethod payment = gateway("abc");
        assertFalse(payment.validate());
        assertFalse(payment.pay(100));
    }

    @Test
    void zeroAmountIsDeclined() {
        assertFalse(gateway("donor@mail.com").pay(0));
    }

    @Test
    void amountIsConvertedToExactCents() {
        long[] sent = new long[1];
        ExternalPaymentGateway gateway = new ExternalPaymentGateway() {
            @Override
            public String makeTransaction(String accountEmail, long amountInCents) {
                sent[0] = amountInCents;
                return "GW-TEST";
            }
        };
        new PaymentGatewayAdapter(gateway, "donor@mail.com").pay(19.99);   // 19.99 * 100 = 1998.999...
        assertEquals(1999, sent[0]);
    }

    @Test
    void refundOnlyAfterPayment() {
        IPaymentMethod payment = gateway("donor@mail.com");
        assertFalse(payment.refund(100));      // nothing paid yet
        payment.pay(100);
        assertTrue(payment.refund(100));
    }
}
