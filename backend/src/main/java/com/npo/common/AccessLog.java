package com.npo.common;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;

/** What the protection proxy decided, kept in memory while the server runs. */
public class AccessLog {

    public record Entry(String id, Date date, String adminName, String action, boolean allowed) {
    }

    private static final int MAX_ENTRIES = 500;           // the oldest entries go first
    private static final List<Entry> entries = new ArrayList<>();
    private static int lastId = 0;

    static synchronized void add(String adminName, String action, boolean allowed) {
        entries.add(new Entry(String.valueOf(++lastId), new Date(), adminName, action, allowed));
        if (entries.size() > MAX_ENTRIES) {
            entries.remove(0);
        }
    }

    /** Newest first. */
    public static synchronized List<Entry> getEntries() {
        List<Entry> newestFirst = new ArrayList<>(entries);
        Collections.reverse(newestFirst);
        return newestFirst;
    }
}
