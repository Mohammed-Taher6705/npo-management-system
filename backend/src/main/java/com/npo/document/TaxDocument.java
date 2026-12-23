package com.npo.document;

import java.util.Map;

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
        for (Donation d : donor.getDonations()) {
            if (d.isCounted()) {
                body = body + "  " + formatDate(d.getDate()) + "  " + d.getType() + "  "
                        + d.getAmount() + " " + d.getCurrency() + "\n";
            }
        }
        Map<String, Double> totals = donor.getTotals();
        if (totals.isEmpty()) {
            totals.put("EGP", 0.0);
        }
        body = body + "\n";
        for (Map.Entry<String, Double> total : totals.entrySet()) {      // one line per currency
            body = body + "Total deductible: " + total.getValue() + " " + total.getKey() + "\n";
        }
        return body;
    }

    // hook overridden: a tax document has its own footer
    @Override
    protected String createFooter() {
        return "----------------------------------------\n"
                + "This statement can be used for tax deduction purposes.\n";
    }
}
