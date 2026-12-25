package com.npo.document;

import java.text.SimpleDateFormat;
import java.util.Date;

/**
 * Template Method pattern: the Abstract Class.
 * generate() is the template method: every document is built with the same steps
 * in the same order (header, body, footer). Subclasses fill in the steps that differ.
 */
public abstract class DocumentGenerator {

    public final String generate() {
        return createHeader() + createBody() + createFooter();
    }

    protected String createHeader() {
        return "ImpactHub\n"
                + getTitle() + "\n"
                + "Issued on: " + formatDate(new Date()) + "\n"
                + "----------------------------------------\n";
    }

    protected abstract String createBody();

    protected String createFooter() {
        return "----------------------------------------\n"
                + "Thank you for supporting ImpactHub.\n";
    }

    protected abstract String getTitle();

    protected String formatDate(Date date) {
        return new SimpleDateFormat("yyyy-MM-dd").format(date);
    }
}
