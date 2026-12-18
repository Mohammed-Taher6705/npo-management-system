package com.npo.document;

import com.npo.donation.Donation;
import com.npo.user.Donor;

/** Template Method pattern: Concrete Class - a tax statement listing all of a donor's completed donations. */
public class TaxDocument extends DocumentGenerator {

    private Donor donor;

    public TaxDocument(Donor donor) {
        this.donor = donor;
    }

    @Override
    protected String getTitle() {
        return "TAX DEDUCTION STATEMENT";
    }

    @Override
    protected String createBody() {
        String body = "Donor: " + donor.getName() + " (" + donor.getEmail() + ")\n"
                + "Donor type: " + donor.getDonorType() + "\n\n"
                + "Completed / received donations:\n";
        double total = 0;
        for (Donation d : donor.getDonations()) {
            if (d.getStatus().equals("COMPLETED") || d.getStatus().equals("RECEIVED")) {
                body = body + "  " + formatDate(d.getDate()) + "  " + d.getType() + "  " + d.getAmount() + "\n";
                total = total + d.getAmount();
            }
        }
        return body + "\nTotal deductible: " + total + "\n";
    }

    // hook overridden: a tax document has its own footer
    @Override
    protected String createFooter() {
        return "----------------------------------------\n"
                + "This statement can be used for tax deduction purposes.\n";
    }
}
