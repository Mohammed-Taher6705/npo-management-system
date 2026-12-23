package com.npo.common;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;

/** What the protection proxy decided, kept in memory while the server runs. */
public class AccessLog {

    public record Entry(String id, Date date, String adminName, String action, boolean allowed) {
    }

    private static final List<Entry> entries = new ArrayList<>();

    static synchronized void add(String adminName, String action, boolean allowed) {
        entries.add(new Entry(String.valueOf(entries.size() + 1), new Date(), adminName, action, allowed));
    }

    /** Newest first. */
    public static synchronized List<Entry> getEntries() {
        List<Entry> newestFirst = new ArrayList<>(entries);
        Collections.reverse(newestFirst);
        return newestFirst;
    }
}
