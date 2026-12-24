package com.npo.event;

import java.util.Date;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** State tests that do not need MongoDB. */
class EventPatternsTest {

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
}
