package com.npo.document;

import com.npo.user.Volunteer;

/** Template Method pattern: Concrete Class - a certificate for a volunteer's total hours. */
public class VolunteerCertificate extends DocumentGenerator {

    private Volunteer volunteer;

    public VolunteerCertificate(Volunteer volunteer) {
        this.volunteer = volunteer;
    }

    @Override
    protected String getTitle() {
        return "CERTIFICATE OF APPRECIATION";
    }

    @Override
    protected String createBody() {
        return "This certifies that " + volunteer.getName() + "\n"
                + "has volunteered a total of " + volunteer.getHours() + " hours with ImpactHub.\n";
    }

    // hook overridden: a certificate ends with a signature line
    @Override
    protected String createFooter() {
        return "----------------------------------------\n"
                + "Signature: ____________________\n"
                + "ImpactHub Volunteer Coordinator\n";
    }
}
