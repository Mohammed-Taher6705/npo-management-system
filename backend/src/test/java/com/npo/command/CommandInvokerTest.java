package com.npo.command;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** The invoker runs a command, keeps it in the history and undoes the newest one first. */
class CommandInvokerTest {

    private final CommandInvoker invoker = CommandInvoker.getInstance();
    private final List<String> calls = new ArrayList<>();

    @BeforeEach
    void setUp() {
        invoker.clearHistory();
    }

    // a command that only writes down what was done to it
    private Command note(String name) {
        return new Command() {
            public void execute() { calls.add("execute " + name); }
            public void undo() { calls.add("undo " + name); }
            public String describe() { return name; }
        };
    }

    @Test
    void thereIsOneInvokerForTheWholeApplication() {
        assertSame(invoker, CommandInvoker.getInstance());
    }

    @Test
    void anExecutedCommandIsRecorded() {
        invoker.executeCommand(note("first"), "Sara");

        assertEquals(List.of("execute first"), calls);
        HistoryEntry entry = invoker.getHistory().get(0);
        assertNotNull(entry.id());
        assertNotNull(entry.executedAt());
        assertEquals("first", entry.description());
        assertEquals("Sara", entry.executedBy());
    }

    @Test
    void historyIsNewestFirstAndUndoTakesTheNewest() {
        invoker.executeCommand(note("first"), "Sara");
        invoker.executeCommand(note("second"), "Sara");
        assertEquals("second", invoker.getHistory().get(0).description());
        assertEquals("first", invoker.getHistory().get(1).description());
        assertNotEquals(invoker.getHistory().get(0).id(), invoker.getHistory().get(1).id());

        assertEquals("second", invoker.undoLastCommand().description());
        assertEquals("undo second", calls.get(2));
        assertEquals(1, invoker.getHistory().size());
    }

    @Test
    void undoWithAnEmptyHistorySaysSo() {
        IllegalStateException e = assertThrows(IllegalStateException.class, invoker::undoLastCommand);
        assertEquals("Nothing to undo", e.getMessage());
    }

    @Test
    void aCommandThatFailsIsNotRecorded() {
        Command broken = new Command() {
            public void execute() { throw new IllegalStateException("refused"); }
            public void undo() { }
            public String describe() { return "broken"; }
        };
        assertThrows(IllegalStateException.class, () -> invoker.executeCommand(broken, "Sara"));
        assertTrue(invoker.getHistory().isEmpty());
    }

    @Test
    void twoRequestsAtOnceRunOneAfterTheOther() throws Exception {
        AtomicInteger running = new AtomicInteger();
        AtomicInteger mostAtOnce = new AtomicInteger();
        Command slow = new Command() {
            public void execute() {
                mostAtOnce.accumulateAndGet(running.incrementAndGet(), Math::max);
                try {
                    Thread.sleep(5);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                running.decrementAndGet();
            }
            public void undo() { }
            public String describe() { return "slow"; }
        };

        ExecutorService pool = Executors.newFixedThreadPool(10);
        CountDownLatch start = new CountDownLatch(1);
        try {
            for (int i = 0; i < 20; i++) {
                pool.submit(() -> {
                    start.await();
                    invoker.executeCommand(slow, "Sara");
                    return null;
                });
            }
            start.countDown();
            pool.shutdown();
            assertTrue(pool.awaitTermination(10, TimeUnit.SECONDS));
        } finally {
            pool.shutdownNow();
        }

        assertEquals(1, mostAtOnce.get());
        assertEquals(20, invoker.getHistory().size());
        assertEquals(20, invoker.getHistory().stream().map(HistoryEntry::id).distinct().count());
    }
}
