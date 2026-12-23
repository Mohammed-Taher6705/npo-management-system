package com.npo.common;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.npo.event.EventController;
import com.npo.lookup.LookupController;
import com.npo.user.Admin;
import com.npo.user.Donor;
import com.npo.user.User;
import com.npo.user.UserController;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** The endpoints outside AdminService also need an administrator. Needs MongoDB. */
class AdminInterceptorTest {

    private final String tag = "guard" + System.nanoTime();
    private MockMvc mvc;
    private Admin admin;
    private Donor donor;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new EventController(), new UserController(), new LookupController())
                .addInterceptors(new AdminInterceptor())
                .build();
        admin = new Admin(tag, tag + "-a@test.org", "0100", "secret", "EMAIL");
        admin.create();
        donor = new Donor(tag, tag + "-d@test.org", "0100", "secret", "EMAIL", "INDIVIDUAL");
        donor.create();
    }

    @AfterEach
    void cleanUp() {
        donor.delete();
        admin.delete();
    }

    private static MockHttpSession sessionOf(User user) {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", user.getId());
        return session;
    }

    @Test
    void guestsAndDonorsAreRefused() throws Exception {
        mvc.perform(get("/api/events")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/lookups/skills")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/events").session(sessionOf(donor))).andExpect(status().isForbidden());
        mvc.perform(get("/api/users/" + admin.getId()).session(sessionOf(donor))).andExpect(status().isForbidden());
    }

    @Test
    void adminsAreLetThrough() throws Exception {
        mvc.perform(get("/api/events").session(sessionOf(admin))).andExpect(status().isOk());
        mvc.perform(get("/api/lookups/skills").session(sessionOf(admin))).andExpect(status().isOk());
    }

    @Test
    void usersMayReadTheirOwnAccountButNotDeleteIt() throws Exception {
        mvc.perform(get("/api/users/" + donor.getId()).session(sessionOf(donor))).andExpect(status().isOk());
        mvc.perform(delete("/api/users/" + donor.getId()).session(sessionOf(donor))).andExpect(status().isForbidden());
    }
}
