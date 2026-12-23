package com.npo.common;

import java.util.Date;
import java.util.List;

import org.bson.Document;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.mongodb.client.model.Filters;
import com.npo.command.CommandInvoker;
import com.npo.command.HistoryEntry;
import com.npo.distribution.DistributionController;
import com.npo.distribution.DistributionService;
import com.npo.event.Event;
import com.npo.event.EventController;
import com.npo.facade.FacadeController;
import com.npo.facade.NpoFacade;
import com.npo.user.Admin;
import com.npo.user.Donor;
import com.npo.user.Volunteer;
import com.npo.volunteer.VolunteerController;
import com.npo.volunteer.VolunteerTask;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** The admin actions on the other pages: only an admin may use them, and they land in the history. Needs MongoDB. */
class AdminEndpointsTest {

    private final DatabaseConnection db = DatabaseConnection.getInstance();
    private final CommandInvoker invoker = CommandInvoker.getInstance();
    private final DistributionService distributions = new DistributionService();
    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(
            new EventController(),
            new VolunteerController(),
            new DistributionController(distributions),
            new FacadeController(new NpoFacade()),
            new AdminController()).build();
    private final String tag = "guard" + System.nanoTime();
    private Admin admin;
    private Donor donor;
    private Volunteer volunteer;

    @BeforeEach
    void setUp() {
        invoker.clearHistory();
        admin = new Admin("Admin " + tag, tag + "-a@test.org", "0100", "secret", "EMAIL");
        admin.create();
        donor = new Donor("Donor " + tag, tag + "-d@test.org", "0100", "secret", "EMAIL", "INDIVIDUAL");
        donor.create();
        volunteer = new Volunteer("Helper " + tag, tag + "-v@test.org", "0100", "secret", "EMAIL", "Weekends");
        volunteer.create();
    }

    @AfterEach
    void cleanUp() {
        invoker.clearHistory();
        db.getCollection("notifications").deleteMany(Filters.in("recipientId", donor.getId(), volunteer.getId()));
        volunteer.delete();
        donor.delete();
        admin.delete();
    }

    private String newestCommand() {
        HistoryEntry entry = invoker.getHistory().get(0);
        assertEquals("Admin " + tag, entry.executedBy());
        return entry.command().getClass().getSimpleName();
    }

    private void undo() throws Exception {
        mockMvc.perform(post("/api/admin/undo").sessionAttr("userId", admin.getId()))
                .andExpect(status().isOk());
    }

    @Test
    void onlyAnAdminChangesAnEventStatus() throws Exception {
        Event e = new Event(tag, "WORKSHOP", new Date(), "Cairo", 5);
        e.create();
        String url = "/api/events/" + e.getId() + "/status";
        String body = "{\"status\": \"ONGOING\"}";
        try {
            mockMvc.perform(put(url).contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isUnauthorized());
            mockMvc.perform(put(url).contentType(MediaType.APPLICATION_JSON).content(body)
                            .sessionAttr("userId", donor.getId()))
                    .andExpect(status().isForbidden());
            assertEquals("UPCOMING", new Event().read(e.getId()).getStatus());

            mockMvc.perform(put(url).contentType(MediaType.APPLICATION_JSON).content(body)
                            .sessionAttr("userId", admin.getId()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("ONGOING"));
            assertEquals("ChangeEventStatus", newestCommand());

            undo();
            assertEquals("UPCOMING", new Event().read(e.getId()).getStatus());
        } finally {
            db.delete("events", e.getId());
        }
    }

    @Test
    void aMoveTheStateRefusesStillAnswers409AndIsNotRecorded() throws Exception {
        Event e = new Event(tag, "WORKSHOP", new Date(), "Cairo", 5);
        e.create();
        try {
            mockMvc.perform(put("/api/events/" + e.getId() + "/status")
                            .contentType(MediaType.APPLICATION_JSON).content("{\"status\": \"COMPLETED\"}")
                            .sessionAttr("userId", admin.getId()))
                    .andExpect(status().isConflict())
                    .andExpect(content().string("'" + tag + "' has not started yet, so it cannot be completed"));
            assertTrue(invoker.getHistory().isEmpty());
        } finally {
            db.delete("events", e.getId());
        }
    }

    @Test
    void onlyAnAdminAssignsAVolunteer() throws Exception {
        VolunteerTask t = new VolunteerTask(tag, new Date(), "Cairo");
        t.create();
        String url = "/api/tasks/" + t.getId() + "/assign";
        String body = "{\"volunteerId\": \"" + volunteer.getId() + "\"}";
        try {
            mockMvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isUnauthorized());
            assertTrue(new VolunteerTask().read(t.getId()).getAssignees().isEmpty());

            mockMvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body)
                            .sessionAttr("userId", admin.getId()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.assignees[0].id").value(volunteer.getId()));
            assertEquals("AssignVolunteer", newestCommand());

            mockMvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body)
                            .sessionAttr("userId", admin.getId()))
                    .andExpect(status().isBadRequest())
                    .andExpect(status().reason("Volunteer already assigned to this task"));
            assertEquals(1, invoker.getHistory().size());

            undo();
            assertTrue(new VolunteerTask().read(t.getId()).getAssignees().isEmpty());
        } finally {
            db.delete("volunteerTasks", t.getId());
        }
    }

    // deleting an event cancels it, so it needs the same login as changing its status
    @Test
    void onlyAnAdminDeletesAnEvent() throws Exception {
        Event e = new Event(tag, "WORKSHOP", new Date(), "Cairo", 5);
        e.create();
        String url = "/api/events/" + e.getId();
        try {
            mockMvc.perform(delete(url))
                    .andExpect(status().isUnauthorized());
            mockMvc.perform(delete(url).sessionAttr("userId", donor.getId()))
                    .andExpect(status().isForbidden());
            assertNotNull(db.selectById("events", e.getId()));

            mockMvc.perform(delete(url).sessionAttr("userId", admin.getId()))
                    .andExpect(status().isNoContent());
            assertNull(db.selectById("events", e.getId()));
            mockMvc.perform(delete(url).sessionAttr("userId", admin.getId()))
                    .andExpect(status().isNotFound())
                    .andExpect(status().reason("Event not found"));
            assertTrue(invoker.getHistory().isEmpty());             // a delete cannot be undone
        } finally {
            db.delete("events", e.getId());
        }
    }

    @Test
    void onlyAnAdminRemovesAVolunteerFromATask() throws Exception {
        VolunteerTask t = new VolunteerTask(tag, new Date(), "Cairo");
        t.create();
        t.assignVolunteer(volunteer);
        String url = "/api/tasks/" + t.getId() + "/assign/" + volunteer.getId();
        try {
            mockMvc.perform(delete(url))
                    .andExpect(status().isUnauthorized());
            mockMvc.perform(delete(url).sessionAttr("userId", donor.getId()))
                    .andExpect(status().isForbidden());
            assertEquals(1, new VolunteerTask().read(t.getId()).getAssignees().size());

            mockMvc.perform(delete(url).sessionAttr("userId", admin.getId()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.assignees").isEmpty());
            assertTrue(new VolunteerTask().read(t.getId()).getAssignees().isEmpty());
        } finally {
            db.delete("volunteerTasks", t.getId());
        }
    }

    @Test
    void onlyAnAdminDistributesADonation() throws Exception {
        String needId = db.insert("needs", new Document("status", "OPEN").append("priority", "LOW"));
        String familyId = db.insert("users", new Document("role", "BENEFICIARY")
                .append("name", "Family " + tag)
                .append("needIds", List.of(needId)));
        String donationId = db.insert("donations", new Document("type", "IN_KIND")
                .append("status", "RECEIVED")
                .append("itemName", "Blankets")
                .append("quantity", 100));
        String body = "{\"beneficiaryId\": \"" + familyId + "\", \"needId\": \"" + needId
                + "\", \"donationId\": \"" + donationId + "\", \"quantity\": 30}";
        try {
            mockMvc.perform(post("/api/distributions").contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isUnauthorized());
            assertEquals(100, distributions.getAvailableQuantity(donationId));

            mockMvc.perform(post("/api/distributions").contentType(MediaType.APPLICATION_JSON).content(body)
                            .sessionAttr("userId", admin.getId()))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.quantity").value(30))
                    .andExpect(jsonPath("$.itemName").value("Blankets"));
            assertEquals("DistributeResource", newestCommand());

            undo();
            assertEquals(100, distributions.getAvailableQuantity(donationId));
            assertEquals("OPEN", db.selectById("needs", needId).getString("status"));
        } finally {
            db.getCollection("distributions").deleteMany(Filters.eq("donationId", donationId));
            db.delete("donations", donationId);
            db.delete("needs", needId);
            db.delete("users", familyId);
        }
    }

    @Test
    void onlyAnAdminSeesTheDashboardAndTheImpactReport() throws Exception {
        mockMvc.perform(get("/api/facade/dashboard"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/facade/impact").sessionAttr("userId", donor.getId()))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/facade/dashboard").sessionAttr("userId", admin.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalUsers").isNumber());
        mockMvc.perform(get("/api/facade/impact").sessionAttr("userId", admin.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fulfillmentRate").isNumber());
    }

    // the pages send their session cookie, also when the backend is on another origin
    @Test
    void theGuardedEndpointsAcceptTheSessionCookieFromTheFrontend() throws Exception {
        for (MockHttpServletRequestBuilder request : List.of(
                put("/api/events/1/status").contentType(MediaType.APPLICATION_JSON).content("{}"),
                post("/api/tasks/1/assign").contentType(MediaType.APPLICATION_JSON).content("{}"),
                delete("/api/tasks/1/assign/1"),
                delete("/api/events/1"),
                post("/api/distributions").contentType(MediaType.APPLICATION_JSON).content("{}"),
                get("/api/facade/dashboard"),
                get("/api/admin/history"))) {
            mockMvc.perform(request.header("Origin", "http://localhost:5173"))
                    .andExpect(header().string("Access-Control-Allow-Credentials", "true"));
        }
    }
}
