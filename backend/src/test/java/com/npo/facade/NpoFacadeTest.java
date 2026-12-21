package com.npo.facade;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.npo.donation.DonationCreator;
import com.npo.donation.MoneyDonation;
import com.npo.donation.InKindDonation;
import com.npo.payment.IPaymentMethod;
import com.npo.user.Donor;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class NpoFacadeTest {

    private NpoFacade facade;
    private Donor donor;
    private DonationCreator creator;
    private IPaymentMethod payment;

    @BeforeEach
    void setUp() {
        facade = new NpoFacade();
        donor = mock(Donor.class);
        creator = mock(DonationCreator.class);
        payment = mock(IPaymentMethod.class);
    }

    @Test
    void successfulMoneyDonationGeneratesReceipt() {

        MoneyDonation donation = mock(MoneyDonation.class);

        when(creator.registerDonation(donor))
                .thenReturn(donation);

        when(donation.getId()).thenReturn("donation-1");
        when(donation.getStatus()).thenReturn("COMPLETED");
        when(donation.getDonor()).thenReturn(donor);
        when(donation.getAmount()).thenReturn(500.0);
        when(donation.getDate()).thenReturn(new java.util.Date());
        when(donation.processPayment()).thenReturn(true);

        NpoFacade.DonationResult result =
                facade.makeDonation(donor, creator, payment);

        assertEquals("donation-1", result.donationId());
        assertEquals("COMPLETED", result.status());
        assertNotNull(result.receipt());

        verify(creator).registerDonation(donor);
        verify(donation).setPaymentMethod(payment);
        verify(donation).processPayment();
    }

    @Test
    void failedPaymentDoesNotGenerateReceipt() {

        MoneyDonation donation = mock(MoneyDonation.class);

        when(creator.registerDonation(donor))
                .thenReturn(donation);

        when(donation.getId()).thenReturn("donation-2");
        when(donation.getStatus()).thenReturn("FAILED");
        when(donation.processPayment()).thenReturn(false);

        NpoFacade.DonationResult result =
                facade.makeDonation(donor, creator, payment);

        assertEquals("FAILED", result.status());
        assertNull(result.receipt());

        verify(donation).setPaymentMethod(payment);
        verify(donation).processPayment();
    }

    @Test
    void moneyDonationWithoutPaymentRemainsPending() {

        MoneyDonation donation = mock(MoneyDonation.class);

        when(creator.registerDonation(donor))
                .thenReturn(donation);

        when(donation.getId()).thenReturn("donation-3");
        when(donation.getStatus()).thenReturn("PENDING");

        NpoFacade.DonationResult result =
                facade.makeDonation(donor, creator, null);

        assertEquals("PENDING", result.status());
        assertNull(result.receipt());

        verify(donation, never()).processPayment();
    }

    @Test
    void inKindDonationGeneratesReceiptWithoutPayment() {

        InKindDonation donation = mock(InKindDonation.class);

        when(creator.registerDonation(donor))
                .thenReturn(donation);

        when(donation.getId()).thenReturn("donation-4");
        when(donation.getStatus()).thenReturn("PENDING");
        when(donation.getDonor()).thenReturn(donor);
        when(donation.getAmount()).thenReturn(200.0);
        when(donation.getDate()).thenReturn(new java.util.Date());

        NpoFacade.DonationResult result =
                facade.makeDonation(donor, creator, null);

        assertEquals("donation-4", result.donationId());
        assertNotNull(result.receipt());

        verify(creator).registerDonation(donor);
        verifyNoInteractions(payment);
    }
}