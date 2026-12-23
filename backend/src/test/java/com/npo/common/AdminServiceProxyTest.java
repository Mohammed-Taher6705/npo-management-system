package com.npo.common;

import java.util.Map;

import org.bson.Document;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.server.ResponseStatusException;

import com.mongodb.client.model.Filters;
import com.npo.beneficiary.BeneficiaryController;
import com.npo.command.CommandInvoker;
import com.npo.command.DeleteUser;
import com.npo.command.HistoryEntry;
import com.npo.user.Admin;
import com.npo.user.Donor;
import com.npo.user.User;
import com.npo.user.UserController;

import static org.junit.jupiter.api.Assertions.*;

/** The protection proxy: only an admin gets through, and every attempt is logged. Needs MongoDB. */
class AdminServiceProxyTest {

    private final DatabaseConnection db = DatabaseConnection.getInstance();
    private final String tag = "proxy" + System.nanoTime();
    private Admin admin;
    private Donor donor;

    @BeforeEach
    void setUp() {
        CommandInvoker.getInstance().clearHistory();
        admin = new Admin("Admin " + tag, tag + "-a@test.org", "0100", "secret", "EMAIL");
        admin.create();
        donor = new Donor("Donor " + tag, tag + "-d@test.org", "0100", "secret", "EMAIL", "INDIVIDUAL");
        donor.create();
    }

    @AfterEach
    void cleanUp() {
        // the second administrator one test registers
        db.getCollection("users").deleteMany(Filters.eq("email", tag + "-2@test.org"));
        donor.delete();
        admin.delete();
    }

    private static MockHttpServletRequest requestFrom(User user) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        if (user != null) {
            request.getSession().setAttribute("userId", user.getId());
        }
        return request;
    }

    private static AccessLog.Entry newestLog() {
        return AccessLog.getEntries().get(0);
    }

    @Test
    void anAdminIsForwardedToTheRealServiceAndLogged() {
        AdminService service = new AdminServiceProxy(requestFrom(admin));

        service.deleteUser(donor.getId());

        assertNull(db.selectById("users", donor.getId()));
        assertEquals("Admin " + tag, newestLog().adminName());
        assertEquals("Delete user", newestLog().action());
        assertTrue(newestLog().allowed());
        assertNotNull(newestLog().id());
        assertNotNull(newestLog().date());
    }

    @Test
    void theRealServiceRunsTheDeleteAsACommandThatCanBeUndone() {
        AdminService service = new AdminServiceProxy(requestFrom(admin));

        service.deleteUser(donor.getId());

        HistoryEntry entry = service.getHistory().get(0);
        assertInstanceOf(DeleteUser.class, entry.command());
        assertEquals("Admin " + tag, entry.executedBy());
        service.undoLastCommand();
        assertNotNull(db.selectById("users", donor.getId()));
    }

    @Test
    void aGuestIsRefusedWith401AndLogged() {
        AdminService service = new AdminServiceProxy(requestFrom(null));

        ResponseStatusException refused = assertThrows(ResponseStatusException.class,
                () -> service.deleteUser(donor.getId()));

        assertEquals(401, refused.getStatusCode().value());
        assertEquals("Please log in first", refused.getReason());
        assertNotNull(db.selectById("users", donor.getId()));       // never forwarded
        assertTrue(CommandInvoker.getInstance().getHistory().isEmpty());
        assertEquals("Not logged in", newestLog().adminName());
        assertEquals("Delete user", newestLog().action());
        assertFalse(newestLog().allowed());
    }

    @Test
    void aNonAdminIsRefusedWith403AndLoggedByName() {
        AdminService service = new AdminServiceProxy(requestFrom(donor));

        ResponseStatusException refused = assertThrows(ResponseStatusException.class,
                () -> service.deleteUser(admin.getId()));

        assertEquals(403, refused.getStatusCode().value());
        assertEquals("Administrator access required", refused.getReason());
        assertNotNull(db.selectById("users", admin.getId()));
        assertEquals("Donor " + tag, newestLog().adminName());
        assertFalse(newestLog().allowed());
    }

    @Test
    void theAdminCheckComesBeforeLookingForTheRecord() {
        ResponseStatusException refused = assertThrows(ResponseStatusException.class,
                () -> new BeneficiaryController().deleteBeneficiary(donor.getId(), requestFrom(null)));
        assertEquals(401, refused.getStatusCode().value());

        ResponseStatusException missing = assertThrows(ResponseStatusException.class,
                () -> new BeneficiaryController().deleteBeneficiary(donor.getId(), requestFrom(admin)));
        assertEquals(404, missing.getStatusCode().value());
        assertEquals("Beneficiary not found", missing.getReason());
    }

    @Test
    void anAccountWithAnUnknownRoleIsNotTreatedAsAnAdmin() {
        String id = db.insert("users", new Document("role", "GUEST").append("name", tag));
        try {
            ResponseStatusException refused = assertThrows(ResponseStatusException.class,
                    () -> new AdminServiceProxy(requestFrom(admin)).deleteUser(id));
            assertEquals(400, refused.getStatusCode().value());
            assertEquals("Unknown role: GUEST", refused.getReason());
            assertNotNull(db.selectById("users", id));
        } finally {
            db.delete("users", id);
        }
    }

    @Test
    void theProxyCreatesAnAdminOnlyForAnAdmin() {
        Admin second = new Admin("Second " + tag, tag + "-2@test.org", "0100", "secret", "EMAIL");

        assertThrows(ResponseStatusException.class,
                () -> new AdminServiceProxy(requestFrom(donor)).createAdmin(second));
        assertNull(second.getId());                                 // never forwarded

        new AdminServiceProxy(requestFrom(admin)).createAdmin(second);
        assertEquals("ADMIN", db.selectById("users", second.getId()).getString("role"));
        assertEquals("Register administrator", newestLog().action());
    }

    @Test
    void onlyAnAdminRegistersAnotherAdmin() {
        UserController users = new UserController();
        Map<String, Object> data = Map.of("role", "ADMIN", "name", "Second " + tag,
                "email", tag + "-2@test.org", "phone", "0100", "password", "secret", "preferredChannel", "EMAIL");

        ResponseStatusException refused = assertThrows(ResponseStatusException.class,
                () -> users.register(data, requestFrom(donor)));
        assertEquals(403, refused.getStatusCode().value());
        assertEquals("Register administrator", newestLog().action());
        assertFalse(newestLog().allowed());

        String id = (String) users.register(data, requestFrom(admin)).get("id");
        assertEquals("ADMIN", db.selectById("users", id).getString("role"));
        assertTrue(newestLog().allowed());
    }

    @Test
    void loggingInThroughTheControllerOpensTheProtectedMethods() {
        UserController users = new UserController();
        MockHttpServletRequest request = new MockHttpServletRequest();

        users.login(Map.of("role", "ADMIN", "email", tag + "-a@test.org", "password", "secret"), request);

        assertTrue(users.listUsers(request).stream().anyMatch(u -> donor.getId().equals(u.get("id"))));
        users.deleteUser(donor.getId(), request);
        assertNull(db.selectById("users", donor.getId()));
        assertEquals("Admin " + tag, newestLog().adminName());
    }
}
