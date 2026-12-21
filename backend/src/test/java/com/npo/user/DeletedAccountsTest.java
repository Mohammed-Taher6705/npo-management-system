package com.npo.user;

import java.util.Date;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.mongodb.client.model.Filters;
import com.npo.beneficiary.Need;
import com.npo.common.DatabaseConnection;
import com.npo.event.Event;
import com.npo.lookup.NeedCategory;
import com.npo.ticket.BasicTicket;
import com.npo.volunteer.VolunteerTask;

import static org.junit.jupiter.api.Assertions.*;

/** Events, tasks and needs must keep working after an account they point to is deleted. Needs MongoDB. */
class DeletedAccountsTest {

    private final DatabaseConnection db = DatabaseConnection.getInstance();
    private final String tag = "gone" + System.nanoTime();
    private Volunteer leaving;
    private Volunteer staying;

    @BeforeEach
    void setUp() {
        leaving = new Volunteer("Leaving", tag + "-1@test.org", "0100", "secret", "EMAIL", "Weekends");
        leaving.create();
        staying = new Volunteer("Staying", tag + "-2@test.org", "0100", "secret", "EMAIL", "Weekends");
        staying.create();
    }

    @AfterEach
    void cleanUp() {
        db.getCollection("notifications").deleteMany(
                Filters.in("recipientId", leaving.getId(), staying.getId()));
        leaving.delete();
        staying.delete();
    }

    @Test
    void eventDropsADeletedAttendee() {
        Event e = new Event(tag, "WORKSHOP", new Date(), "Cairo", 5);
        e.create();
        try {
            e.register(leaving, new BasicTicket(100, "Basic ticket"));
            e.register(staying, new BasicTicket(100, "Basic ticket"));
            leaving.delete();

            Event loaded = new Event().read(e.getId());
            assertEquals(1, loaded.getAttendees().size());
            assertEquals(1, loaded.remind(""));
            loaded.edit();
            assertEquals(1, new Event().read(e.getId()).getAttendees().size());
        } finally {
            db.delete("events", e.getId());
        }
    }

    @Test
    void taskDropsADeletedVolunteer() {
        VolunteerTask t = new VolunteerTask(tag, new Date(), "Cairo");
        t.create();
        try {
            assertTrue(t.assignVolunteer(leaving));
            leaving.delete();

            VolunteerTask loaded = new VolunteerTask().read(t.getId());
            assertTrue(loaded.getAssignees().isEmpty());
            loaded.changeLocation("Giza");
            assertTrue(new VolunteerTask().read(t.getId()).assignVolunteer(staying));
        } finally {
            db.delete("volunteerTasks", t.getId());
        }
    }

    @Test
    void taskCannotMoveToADateAnAssigneeIsUnavailable() {
        Date dayOff = new Date(2_000_000_000_000L);
        staying.addUnavailableDate(dayOff);
        VolunteerTask t = new VolunteerTask(tag, new Date(), "Cairo");
        t.create();
        try {
            t.assignVolunteer(staying);
            assertThrows(IllegalStateException.class, () -> t.changeDate(dayOff));
            assertNotEquals(dayOff, new VolunteerTask().read(t.getId()).getDate());
        } finally {
            db.delete("volunteerTasks", t.getId());
        }
    }

    @Test
    void deletingABeneficiaryDeletesTheirNeeds() {
        NeedCategory category = new NeedCategory("Food " + tag, "test category");
        category.create();
        Beneficiary b = new Beneficiary(tag, tag + "-3@test.org", "0100", "secret", "SMS", "Cairo", 4);
        b.create();
        Need need = new Need(category, "LOW");
        need.create();
        b.addNeed(need);
        try {
            b.delete();
            assertNull(db.selectById("needs", need.getId()));
        } finally {
            category.delete();
        }
    }

    @Test
    void twoAccountsCannotShareAnEmail() {
        assertThrows(IllegalArgumentException.class, () -> staying.setEmail(tag + "-1@test.org"));
        staying.setEmail(tag + "-2@test.org");          // keeping your own email is fine
    }
}
