package com.npo.command;

import java.util.Date;

/** One line of the admin history: the command that ran, what it did, who ran it and when. */
public record HistoryEntry(String id, Date executedAt, Command command, String description, String executedBy) {
}
