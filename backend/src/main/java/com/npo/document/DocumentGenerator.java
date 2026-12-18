package com.npo.document;

import java.text.SimpleDateFormat;
import java.util.Date;

/**
 * Template Method pattern: the Abstract Class.
 * generate() is the template method: every document is built with the same steps
 * in the same order (header, body, footer). Subclasses fill in the steps that differ.
 */
public abstract class DocumentGenerator {

    // the template method (final: subclasses cannot change the order of the steps)
    public final String generate() {
        return createHeader() + createBody() + createFooter();
    }

    // step 1: same for every document, only the title changes
    protected String createHeader() {
        return "ImpactHub\n"
                + getTitle() + "\n"
                + "Issued on: " + formatDate(new Date()) + "\n"
                + "----------------------------------------\n";
    }

    // step 2: each document has its own body
    protected abstract String createBody();

    // step 3: hook - a default footer that subclasses may override
    protected String createFooter() {
        return "----------------------------------------\n"
                + "Thank you for supporting ImpactHub.\n";
    }

    // each document has its own title
    protected abstract String getTitle();

    protected String formatDate(Date date) {
        return new SimpleDateFormat("yyyy-MM-dd").format(date);
    }
}
