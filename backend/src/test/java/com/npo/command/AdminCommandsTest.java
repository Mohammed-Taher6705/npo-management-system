package com.npo.command;

import java.util.Date;
import java.util.List;

import org.bson.Document;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import com.mongodb.client.model.Filters;
import com.npo.beneficiary.Need;
import com.npo.common.DatabaseConnection;
import com.npo.distribution.DistributionService;
import com.npo.event.Event;
import com.npo.lookup.NeedCategory;
import com.npo.ticket.BasicTicket;
import com.npo.user.Beneficiary;
import com.npo.user.Donor;
import com.npo.user.Volunteer;
import com.npo.volunteer.VolunteerTask;

import static org.junit.jupiter.api.Assertions.*;

/** Each admin command on the real database: execute does the action, undo takes it back. Needs MongoDB. */
class AdminCommandsTest {

    private final DatabaseConnection db = DatabaseConnection.getInstance();
    private final String tag = "cmd" + System.nanoTime();
    private Donor donor;
    private Volunteer volunteer;

    @BeforeEach
    void setUp() {
        donor = new Donor("Donor " + tag, tag + "-d@test.org", "0100", "secret", "EMAIL", "INDIVIDUAL");
        donor.create();
        volunteer = new Volunteer("Helper " + tag, tag + "-v@test.org", "0100", "secret", "EMAIL", "Weekends");
        volunteer.create();
    }

    @AfterEach
    void cleanUp() {
        db.getCollection("notifications").deleteMany(Filters.in("recipientId", donor.getId(), volunteer.getId()));
        donor.delete();
        volunteer.delete();
    }

    // ----- ChangeEventStatus -----

    private Event newEventWithTheDonor() {
        Event e = new Event(tag, "WORKSHOP", new Date(), "Cairo", 5);
        e.create();
        e.register(donor, new BasicTicket(100, "Basic ticket"));
        return e;
    }

    private String statusOf(Event e) {
        return new Event().read(e.getId()).getStatus();
    }

    @Test
    void changingAnEventStatusCanBeUndone() {
        Event e = newEventWithTheDonor();
        try {
            ChangeEventStatus command = new ChangeEventStatus(e, "ONGOING");
            command.execute();
            assertEquals("ONGOING", statusOf(e));
            assertEquals("Changed event '" + tag + "' from UPCOMING to ONGOING", command.describe());

            command.undo();
            assertEquals("UPCOMING", statusOf(e));
        } finally {
            db.delete("events", e.getId());
        }
    }

    @Test
    void undoingAStatusKeepsTheAttendanceMarkedAfterIt() {
        Event e = newEventWithTheDonor();
        try {
            ChangeEventStatus command = new ChangeEventStatus(e, "ONGOING");
            command.execute();
            new Event().read(e.getId()).markAttended(donor.getId());

            command.undo();
            assertTrue(new Event().read(e.getId()).getRegistrations().find(donor.getId()).isAttended());
        } finally {
            db.delete("events", e.getId());
        }
    }

    @Test
    void aStatusThatMovedOnSinceIsNotUndone() {
        Event e = newEventWithTheDonor();
        try {
            ChangeEventStatus command = new ChangeEventStatus(e, "ONGOING");
            command.execute();
            new Event().read(e.getId()).changeStatus("COMPLETED");

            assertThrows(IllegalStateException.class, command::undo);
            assertEquals("COMPLETED", statusOf(e));
        } finally {
            db.delete("events", e.getId());
        }
    }

    @Test
    void theStatusOfADeletedEventCannotBeUndone() {
        Event e = newEventWithTheDonor();
        ChangeEventStatus command = new ChangeEventStatus(e, "ONGOING");
        command.execute();
        db.delete("events", e.getId());

        assertThrows(IllegalStateException.class, command::undo);
        assertNull(db.selectById("events", e.getId()));
    }

    // ----- AssignVolunteer -----

    private VolunteerTask newTask() {
        VolunteerTask t = new VolunteerTask(tag, new Date(), "Cairo");
        t.create();
        return t;
    }

    private List<String> volunteersOf(VolunteerTask t) {
        return db.selectById("volunteerTasks", t.getId()).getList("volunteerIds", String.class);
    }

    @Test
    void assigningAVolunteerCanBeUndone() {
        VolunteerTask t = newTask();
        try {
            AssignVolunteer command = new AssignVolunteer(t, volunteer);
            command.execute();
            assertEquals(List.of(volunteer.getId()), volunteersOf(t));
            assertEquals("Assigned Helper " + tag + " to task '" + tag + "'", command.describe());

            command.undo();
            assertEquals(List.of(), volunteersOf(t));
        } finally {
            db.delete("volunteerTasks", t.getId());
        }
    }

    @Test
    void undoingAnAssignmentKeepsLaterChangesToTheTask() {
        VolunteerTask t = newTask();
        try {
            AssignVolunteer command = new AssignVolunteer(t, volunteer);
            command.execute();
            new VolunteerTask().read(t.getId()).changeLocation("Giza");

            command.undo();
            assertEquals("Giza", new VolunteerTask().read(t.getId()).getLocation());
            assertEquals(List.of(), volunteersOf(t));
        } finally {
            db.delete("volunteerTasks", t.getId());
        }
    }

    @Test
    void assigningRefusesWithTheSameAnswersAsBefore() {
        VolunteerTask t = newTask();
        try {
            new AssignVolunteer(t, volunteer).execute();
            ResponseStatusException twice = assertThrows(ResponseStatusException.class,
                    () -> new AssignVolunteer(t, volunteer).execute());
            assertEquals(400, twice.getStatusCode().value());
            assertEquals("Volunteer already assigned to this task", twice.getReason());

            new VolunteerTask().read(t.getId()).removeVolunteer(volunteer);
            volunteer.addUnavailableDate(t.getDate());
            ResponseStatusException busy = assertThrows(ResponseStatusException.class,
                    () -> new AssignVolunteer(new VolunteerTask().read(t.getId()), volunteer).execute());
            assertEquals(400, busy.getStatusCode().value());
            assertEquals("Volunteer is unavailable on the task's date", busy.getReason());
        } finally {
            db.delete("volunteerTasks", t.getId());
        }
    }

    // ----- DeleteUser -----

    @Test
    void deletingAUserCanBeUndone() {
        Document before = db.selectById("users", donor.getId());
        DeleteUser command = new DeleteUser(donor);

        command.execute();
        assertNull(db.selectById("users", donor.getId()));
        assertEquals("Deleted donor account 'Donor " + tag + "'", command.describe());

        command.undo();
        assertEquals(before, db.selectById("users", donor.getId()));
    }

    @Test
    void undoingADeletedBeneficiaryBringsTheNeedsBack() {
        NeedCategory category = new NeedCategory("Food " + tag, "test category");
        category.create();
        Beneficiary family = new Beneficiary("Family " + tag, tag + "-f@test.org", "0100", "secret", "SMS", "Cairo", 4);
        family.create();
        Need need = new Need(category, "LOW");
        need.create();
        family.addNeed(need);
        try {
            Document userBefore = db.selectById("users", family.getId());
            Document needBefore = db.selectById("needs", need.getId());
            DeleteUser command = new DeleteUser(new Beneficiary().read(family.getId()));

            command.execute();
            assertNull(db.selectById("users", family.getId()));
            assertNull(db.selectById("needs", need.getId()));
            assertEquals("Deleted beneficiary account 'Family " + tag + "' with 1 need(s)", command.describe());

            command.undo();
            assertEquals(userBefore, db.selectById("users", family.getId()));
            assertEquals(needBefore, db.selectById("needs", need.getId()));
        } finally {
            db.delete("needs", need.getId());
            db.delete("users", family.getId());
            category.delete();
        }
    }

    @Test
    void anAccountWhoseEmailWasTakenIsNotRestored() {
        DeleteUser command = new DeleteUser(donor);
        command.execute();
        Donor newcomer = new Donor("New " + tag, tag + "-d@test.org", "0100", "secret", "EMAIL", "INDIVIDUAL");
        newcomer.create();
        try {
            assertThrows(IllegalStateException.class, command::undo);
            assertNull(db.selectById("users", donor.getId()));
        } finally {
            newcomer.delete();
        }
    }

    // ----- DistributeResource -----

    @Test
    void distributingADonationCanBeUndone() {
        DistributionService service = new DistributionService();
        String needId = db.insert("needs", new Document("status", "OPEN").append("priority", "LOW"));
        String familyId = db.insert("users", new Document("role", "BENEFICIARY")
                .append("name", "Family " + tag)
                .append("needIds", List.of(needId)));
        String donationId = db.insert("donations", new Document("type", "IN_KIND")
                .append("status", "RECEIVED")
                .append("itemName", "Blankets")
                .append("quantity", 100));
        try {
            DistributeResource command = new DistributeResource(service, familyId, needId, donationId, 20);

            command.execute();
            assertEquals("FULFILLED", db.selectById("needs", needId).getString("status"));
            assertEquals(80, service.getAvailableQuantity(donationId));
            assertEquals(20, command.getDistribution().getQuantity());
            assertEquals("Distributed 20 x Blankets to Family " + tag, command.describe());

            command.undo();
            assertEquals("OPEN", db.selectById("needs", needId).getString("status"));
            assertEquals(100, service.getAvailableQuantity(donationId));
            assertTrue(db.select("distributions", Filters.eq("donationId", donationId)).isEmpty());
        } finally {
            db.getCollection("distributions").deleteMany(Filters.eq("donationId", donationId));
            db.delete("donations", donationId);
            db.delete("needs", needId);
            db.delete("users", familyId);
        }
    }
}
