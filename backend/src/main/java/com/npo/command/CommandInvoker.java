package com.npo.command;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Stack;

/**
 * Command pattern: the Invoker. It runs commands, keeps them in a history and undoes the newest one.
 * Singleton, like DatabaseConnection: the whole application shares one history.
 */
public class CommandInvoker {

    private static volatile CommandInvoker instance;

    private Stack<HistoryEntry> history = new Stack<>();   // lives in memory: empty after a restart
    private int lastId = 0;

    private CommandInvoker() {
    }

    public static CommandInvoker getInstance() {
        if (instance == null) {
            synchronized (CommandInvoker.class) {
                if (instance == null) {
                    instance = new CommandInvoker();
                }
            }
        }
        return instance;
    }

    // synchronized: two requests at the same moment take turns
    public synchronized void executeCommand(Command command, String executedBy) {
        command.execute();                      // a command that fails throws here and is not recorded
        history.push(new HistoryEntry(String.valueOf(++lastId), new Date(), command,
                command.describe(), executedBy));
    }

    public synchronized HistoryEntry undoLastCommand() {
        if (history.isEmpty()) {
            throw new IllegalStateException("Nothing to undo");
        }
        HistoryEntry entry = history.pop();
        try {
            entry.command().undo();
        } catch (IllegalStateException e) {
            throw e;                    // it can never be undone, so it leaves the history
        } catch (RuntimeException e) {
            history.push(entry);        // e.g. the database did not answer: it can be tried again
            throw e;
        }
        return entry;
    }

    /** Newest first. */
    public synchronized List<HistoryEntry> getHistory() {
        List<HistoryEntry> newestFirst = new ArrayList<>(history);
        Collections.reverse(newestFirst);
        return newestFirst;
    }

    public synchronized void clearHistory() {
        history.clear();
    }
}
