package com.npo.common;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.npo.command.CommandInvoker;
import com.npo.command.DeleteUser;
import com.npo.user.Admin;
import com.npo.user.Donor;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** GET /api/admin/history, POST /api/admin/undo and GET /api/admin/logs. Needs MongoDB. */
class AdminControllerTest {

    private final DatabaseConnection db = DatabaseConnection.getInstance();
    private final CommandInvoker invoker = CommandInvoker.getInstance();
    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new AdminController()).build();
    private final String tag = "admin" + System.nanoTime();
    private Admin admin;
    private Donor first;
    private Donor second;

    @BeforeEach
    void setUp() {
        invoker.clearHistory();
        admin = new Admin("Admin " + tag, tag + "-a@test.org", "0100", "secret", "EMAIL");
        admin.create();
        first = new Donor("First " + tag, tag + "-1@test.org", "0100", "secret", "EMAIL", "INDIVIDUAL");
        first.create();
        second = new Donor("Second " + tag, tag + "-2@test.org", "0100", "secret", "EMAIL", "INDIVIDUAL");
        second.create();
    }

    @AfterEach
    void cleanUp() {
        invoker.clearHistory();
        first.delete();
        second.delete();
        admin.delete();
    }

    @Test
    void historyListsTheCommandsNewestFirst() throws Exception {
        invoker.executeCommand(new DeleteUser(first), "Admin " + tag);
        invoker.executeCommand(new DeleteUser(second), "Admin " + tag);

        mockMvc.perform(get("/api/admin/history").sessionAttr("userId", admin.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").isNotEmpty())
                .andExpect(jsonPath("$[0].executedAt").isNotEmpty())
                .andExpect(jsonPath("$[0].command").value("DeleteUser"))
                .andExpect(jsonPath("$[0].description").value("Deleted donor account 'Second " + tag + "'"))
                .andExpect(jsonPath("$[0].executedBy").value("Admin " + tag))
                .andExpect(jsonPath("$[1].description").value("Deleted donor account 'First " + tag + "'"));
    }

    @Test
    void undoReversesTheNewestCommand() throws Exception {
        invoker.executeCommand(new DeleteUser(first), "Admin " + tag);
        invoker.executeCommand(new DeleteUser(second), "Admin " + tag);

        mockMvc.perform(post("/api/admin/undo").sessionAttr("userId", admin.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.description").value("Deleted donor account 'Second " + tag + "'"));

        assertNotNull(db.selectById("users", second.getId()));
        assertNull(db.selectById("users", first.getId()));
        assertEquals(1, invoker.getHistory().size());
    }

    @Test
    void undoWithNothingToUndoAnswers409() throws Exception {
        mockMvc.perform(post("/api/admin/undo").sessionAttr("userId", admin.getId()))
                .andExpect(status().isConflict())
                .andExpect(content().string("Nothing to undo"));
    }

    @Test
    void logsListTheDecisionsNewestFirst() throws Exception {
        mockMvc.perform(get("/api/admin/history").sessionAttr("userId", admin.getId()));

        mockMvc.perform(get("/api/admin/logs").sessionAttr("userId", admin.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").isNotEmpty())
                .andExpect(jsonPath("$[0].date").isNotEmpty())
                .andExpect(jsonPath("$[0].adminName").value("Admin " + tag))
                .andExpect(jsonPath("$[0].action").value("View admin logs"))
                .andExpect(jsonPath("$[0].allowed").value(true))
                .andExpect(jsonPath("$[1].action").value("View command history"));
    }

    @Test
    void theAdminEndpointsAreClosedToGuestsAndDonors() throws Exception {
        invoker.executeCommand(new DeleteUser(second), "Admin " + tag);

        mockMvc.perform(get("/api/admin/history"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/admin/undo").sessionAttr("userId", first.getId()))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/logs"))
                .andExpect(status().isUnauthorized());

        assertNull(db.selectById("users", second.getId()));         // nothing was undone
        AccessLog.Entry refusedUndo = AccessLog.getEntries().get(1);
        assertEquals("First " + tag, refusedUndo.adminName());
        assertEquals("Undo last command", refusedUndo.action());
        assertFalse(refusedUndo.allowed());
    }
}
