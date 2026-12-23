package com.npo.document;

import com.npo.donation.Donation;

/** Template Method pattern: Concrete Class - a receipt for one donation. */
public class DonationReceipt extends DocumentGenerator {

    private Donation donation;

    public DonationReceipt(Donation donation) {
        this.donation = donation;
    }

    @Override
    protected String getTitle() {
        return "DONATION RECEIPT";
    }

    @Override
    protected String createBody() {
        String donorName = donation.getDonor().getName();
        return "Receipt no: " + donation.getId() + "\n"
                + "Donor: " + (donorName == null ? "(deleted account)" : donorName) + "\n"
                + "Type: " + donation.getType() + "\n"
                + "Value: " + donation.getAmount() + " " + donation.getCurrency() + "\n"
                + "Date: " + formatDate(donation.getDate()) + "\n"
                + "Status: " + donation.getStatus() + "\n";
    }
    // uses the default footer
}
