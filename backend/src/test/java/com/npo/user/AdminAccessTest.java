package com.npo.user;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import com.npo.beneficiary.BeneficiaryController;
import com.npo.common.DatabaseConnection;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Deleting accounts goes through the protection proxy. Needs MongoDB. */
class AdminAccessTest {

    private final DatabaseConnection db = DatabaseConnection.getInstance();
    private final String tag = "access" + System.nanoTime();
    private Admin admin;
    private Donor donor;

    @BeforeEach
    void setUp() {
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

    private static HttpServletRequest loggedInAs(User user) {
        HttpSession session = mock(HttpSession.class);
        when(session.getAttribute("userId")).thenReturn(user.getId());
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getSession(false)).thenReturn(session);
        return request;
    }

    @Test
    void onlyAnAdminCanDeleteAccounts() {
        UserController users = new UserController();
        HttpServletRequest nobody = mock(HttpServletRequest.class);      // no session

        assertThrows(ResponseStatusException.class, () -> users.deleteUser(donor.getId(), nobody));
        assertThrows(ResponseStatusException.class, () -> users.deleteUser(donor.getId(), loggedInAs(donor)));
        assertThrows(ResponseStatusException.class,
                () -> new BeneficiaryController().deleteBeneficiary(donor.getId(), nobody));
        assertNotNull(db.selectById("users", donor.getId()));

        users.deleteUser(donor.getId(), loggedInAs(admin));
        assertNull(db.selectById("users", donor.getId()));
    }
}
