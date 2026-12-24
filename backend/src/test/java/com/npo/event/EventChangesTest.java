package com.npo.event;

import java.util.Date;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.mongodb.client.model.Filters;
import com.npo.common.DatabaseConnection;
import com.npo.ticket.BasicTicket;
import com.npo.user.Donor;
import com.npo.user.User;

import static org.junit.jupiter.api.Assertions.*;

/** Editing events: attendees hear of changes, closed events stay as they are. Needs MongoDB. */
class EventChangesTest {

    private final DatabaseConnection db = DatabaseConnection.getInstance();
    private final String tag = "change" + System.nanoTime();
    private final Date day = new Date(1_900_000_000_000L);
    private Donor attendee;
    private Event event;

    @BeforeEach
    void setUp() {
        attendee = new Donor(tag, tag + "@test.org", "01000000000", "secret", "EMAIL", "INDIVIDUAL");
        attendee.create();
        event = new Event(tag, "WORKSHOP", day, "Hall A", 5);
        event.create();
        assertTrue(event.register(attendee, new BasicTicket(100, "Basic ticket")));
    }

    @AfterEach
    void cleanUp() {
        db.delete("events", event.getId());
        db.getCollection("notifications").deleteMany(Filters.eq("recipientId", attendee.getId()));
        attendee.delete();
    }

    private int notices() {
        return db.select("notifications", Filters.eq("recipientId", attendee.getId())).size();
    }

    @Test
    void attendeesAreToldWhenTheEventMoves() {
        int before = notices();
        event.changeDetails(tag + " renamed", day, "Hall A", 6);      // nothing moved
        assertEquals(before, notices());
        event.changeDetails(tag, day, "Hall B", 6);
        assertEquals(before + 1, notices());
    }

    @Test
    void aCompletedEventCannotBeChanged() {
        event.changeStatus("ONGOING");
        event.changeStatus("COMPLETED");
        assertThrows(IllegalStateException.class, () -> event.changeDetails("x", day, "y", 1));
        assertThrows(IllegalStateException.class, () -> event.cancelRegistration(attendee));
        assertThrows(IllegalStateException.class, () -> event.leaveWaitingList(attendee));
        assertEquals(1, new Event().read(event.getId()).getAttendees().size());
    }

    @Test
    void theWaitingListIsFirstComeFirstServed() {
        Donor second = donor("second");
        Donor third = donor("third");
        Donor fourth = donor("fourth");
        BasicTicket ticket = new BasicTicket(100, "Basic ticket");
        try {
            event.changeDetails(tag, day, "Hall A", 1);                   // the only seat is taken
            assertFalse(event.register(second, ticket));
            assertTrue(event.joinWaitingList(second, ticket));
            assertTrue(event.joinWaitingList(third, ticket));
            assertTrue(event.joinWaitingList(fourth, ticket));
            assertFalse(event.joinWaitingList(third, ticket));            // already waiting

            event.leaveWaitingList(third);
            event.leaveWaitingList(third);                                // not waiting any more: no effect
            event.cancelRegistration(attendee);                           // the free seat goes to the first one

            Event saved = new Event().read(event.getId());
            assertEquals(List.of(second.getId()), saved.getAttendees().stream().map(User::getId).toList());
            assertEquals(List.of(fourth.getId()), saved.getWaitingList().stream().map(User::getId).toList());
        } finally {
            for (Donor d : List.of(second, third, fourth)) {
                db.getCollection("notifications").deleteMany(Filters.eq("recipientId", d.getId()));
                d.delete();
            }
        }
    }

    private Donor donor(String name) {
        Donor d = new Donor(name, name + tag + "@test.org", "01000000000", "secret", "EMAIL", "INDIVIDUAL");
        d.create();
        return d;
    }
}
