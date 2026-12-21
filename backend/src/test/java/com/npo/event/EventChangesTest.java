package com.npo.event;

import java.util.Date;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.mongodb.client.model.Filters;
import com.npo.common.DatabaseConnection;
import com.npo.ticket.BasicTicket;
import com.npo.user.Donor;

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
}
