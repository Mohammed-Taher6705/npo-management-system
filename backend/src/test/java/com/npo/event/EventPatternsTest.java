package com.npo.event;

import java.util.Date;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.npo.common.IIterator;
import com.npo.ticket.BasicTicket;
import com.npo.user.User;

import static org.junit.jupiter.api.Assertions.*;

/** State and Iterator tests that do not need MongoDB. */
class EventPatternsTest {

    /** A user with an id, without touching the database. */
    private static User user(String userId) {
        return new User() {
            { id = userId; }
        };
    }

    private static Registration reg(String userId) {
        return new Registration(user(userId), new BasicTicket(100, "Basic ticket"));
    }

    // ----- State -----

    @Test
    void savedStatusRebuildsTheRightState() {
        assertInstanceOf(UpcomingState.class, EventState.fromName("UPCOMING"));
        assertInstanceOf(OngoingState.class, EventState.fromName("ONGOING"));
        assertInstanceOf(CompletedState.class, EventState.fromName("COMPLETED"));
        assertInstanceOf(CancelledState.class, EventState.fromName("CANCELLED"));
        assertInstanceOf(UpcomingState.class, EventState.fromName(null));   // old events
    }

    @Test
    void onlyUpcomingEventsTakeRegistrationsAndReminders() {
        assertTrue(new UpcomingState().canRegister());
        assertTrue(new UpcomingState().canRemind());
        assertFalse(new OngoingState().canRegister());
        assertFalse(new CompletedState().canRegister());
        assertFalse(new CancelledState().canRemind());
    }

    @Test
    void allowedMovesPerState() {
        assertEquals(List.of("ONGOING", "CANCELLED"), new UpcomingState().nextStatuses());
        assertEquals(List.of("COMPLETED", "CANCELLED"), new OngoingState().nextStatuses());
        assertTrue(new CompletedState().nextStatuses().isEmpty());
        assertTrue(new CancelledState().nextStatuses().isEmpty());
    }

    @Test
    void invalidMovesAreRejected() {
        Event e = new Event("Gala", "FUNDRAISER", new Date(), "Cairo", 10);
        assertThrows(IllegalStateException.class, () -> e.changeStatus("COMPLETED"));   // UPCOMING -> COMPLETED
        assertThrows(IllegalStateException.class, () -> e.changeStatus("UPCOMING"));
        assertThrows(IllegalStateException.class, () -> new CompletedState().cancel(e));
        assertThrows(IllegalStateException.class, () -> new CancelledState().start(e));
        assertThrows(IllegalStateException.class, () -> new OngoingState().start(e));
        assertEquals("UPCOMING", e.getStatus());                                        // unchanged
    }

    // ----- Iterator -----

    @Test
    void registrationIteratorVisitsEveryItemInOrder() {
        RegistrationCollection regs = new RegistrationCollection();
        regs.add(reg("a"));
        regs.add(reg("b"));
        regs.add(reg("c"));

        StringBuilder seen = new StringBuilder();
        IIterator<Registration> it = regs.createIterator();
        while (it.hasNext()) {
            seen.append(it.next().getAttendee().getId());
        }
        assertEquals("abc", seen.toString());
        assertThrows(java.util.NoSuchElementException.class, it::next);

        assertTrue(regs.contains("b"));
        assertNotNull(regs.remove("b"));
        assertFalse(regs.contains("b"));
        assertEquals(2, regs.size());
    }

    @Test
    void waitingListIsFirstComeFirstServed() {
        WaitingListCollection waiting = new WaitingListCollection();
        assertEquals(1, waiting.enqueue(reg("x")));
        assertEquals(2, waiting.enqueue(reg("y")));
        assertEquals(3, waiting.enqueue(reg("z")));

        waiting.remove("y");
        assertEquals("x", waiting.dequeue().getAttendee().getId());
        assertEquals("z", waiting.dequeue().getAttendee().getId());
        assertNull(waiting.dequeue());
        assertTrue(waiting.isEmpty());
    }
}
