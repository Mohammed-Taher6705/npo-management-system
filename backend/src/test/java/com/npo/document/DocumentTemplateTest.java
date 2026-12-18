package com.npo.document;

import org.junit.jupiter.api.Test;

import com.npo.donation.MoneyDonation;
import com.npo.user.Donor;
import com.npo.user.Volunteer;

import static org.junit.jupiter.api.Assertions.*;

/** Template Method tests that do not need MongoDB. */
class DocumentTemplateTest {

    private static Donor donor() {
        return new Donor("Ali", "ali@mail.com", "0100", "pass", "EMAIL", "INDIVIDUAL");
    }

    @Test
    void receiptFollowsHeaderBodyFooterOrder() {
        DocumentGenerator doc = new DonationReceipt(new MoneyDonation(donor(), 500, "EGP"));
        String text = doc.generate();
        assertTrue(text.startsWith("ImpactHub\nDONATION RECEIPT"));                  // header
        assertTrue(text.indexOf("Donor: Ali") > text.indexOf("Issued on:"));        // body after header
        assertTrue(text.endsWith("Thank you for supporting ImpactHub.\n"));         // default footer
    }

    @Test
    void certificateOverridesTheFooterHook() {
        Volunteer v = new Volunteer("Sara", "sara@mail.com", "0100", "pass", "EMAIL", "Weekends");
        String text = new VolunteerCertificate(v).generate();
        assertTrue(text.startsWith("ImpactHub\nCERTIFICATE OF APPRECIATION"));
        assertTrue(text.contains("This certifies that Sara"));
        assertTrue(text.endsWith("ImpactHub Volunteer Coordinator\n"));
        assertFalse(text.contains("Thank you for supporting"));                     // default footer replaced
    }

    @Test
    void everyDocumentSharesTheSameHeaderStep() {
        DocumentGenerator receipt = new DonationReceipt(new MoneyDonation(donor(), 100, "EGP"));
        DocumentGenerator certificate = new VolunteerCertificate(new Volunteer());
        assertTrue(receipt.generate().contains("Issued on:"));
        assertTrue(certificate.generate().contains("Issued on:"));
    }
}
