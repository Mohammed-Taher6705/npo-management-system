package com.npo.common;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import java.util.List;
import java.util.Map;

import org.bson.Document;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.npo.command.HistoryEntry;
import com.npo.distribution.Distribution;
import com.npo.distribution.DistributionService;
import com.npo.event.Event;
import com.npo.facade.NpoFacade;
import com.npo.user.Admin;
import com.npo.volunteer.VolunteerTask;

/**
 * Protection Proxy:
 * Checks whether the current session belongs to an administrator
 * before allowing access to sensitive operations.
 *
 * Every decision is written to the AccessLog, and only an allowed call
 * is forwarded to the real service.
 */
public class AdminServiceProxy implements AdminService {

    private final HttpServletRequest request;     // who is asking
    private AdminService realService;             // created on the first allowed call

    public AdminServiceProxy(HttpServletRequest request) {
        this.request = request;
    }

    @Override
    public List<Document> getAllUsers() {
        checkAccess("View all users");
        return realService.getAllUsers();
    }

    @Override
    public void createAdmin(Admin newAdmin) {
        checkAccess("Register administrator");
        realService.createAdmin(newAdmin);
    }

    @Override
    public void deleteUser(String userId) {
        checkAccess("Delete user");
        realService.deleteUser(userId);
    }

    @Override
    public void deleteBeneficiary(String beneficiaryId) {
        checkAccess("Delete beneficiary");
        realService.deleteBeneficiary(beneficiaryId);
    }

    @Override
    public Event changeEventStatus(String eventId, String status) {
        checkAccess("Change event status");
        return realService.changeEventStatus(eventId, status);
    }

    @Override
    public void deleteEvent(String eventId) {
        checkAccess("Delete event");
        realService.deleteEvent(eventId);
    }

    @Override
    public VolunteerTask assignVolunteer(String taskId, String volunteerId) {
        checkAccess("Assign volunteer");
        return realService.assignVolunteer(taskId, volunteerId);
    }

    @Override
    public VolunteerTask removeVolunteer(String taskId, String volunteerId) {
        checkAccess("Remove volunteer");
        return realService.removeVolunteer(taskId, volunteerId);
    }

    @Override
    public Distribution distribute(DistributionService distributions, String beneficiaryId, String needId,
                                   String donationId, int quantity) {
        checkAccess("Distribute donation");
        return realService.distribute(distributions, beneficiaryId, needId, donationId, quantity);
    }

    @Override
    public Map<String, Object> getDashboardStats(NpoFacade facade) {
        checkAccess("View dashboard");
        return realService.getDashboardStats(facade);
    }

    @Override
    public Map<String, Object> getImpactReport(NpoFacade facade) {
        checkAccess("View impact report");
        return realService.getImpactReport(facade);
    }

    @Override
    public List<HistoryEntry> getHistory() {
        checkAccess("View command history");
        return realService.getHistory();
    }

    @Override
    public HistoryEntry undoLastCommand() {
        checkAccess("Undo last command");
        return realService.undoLastCommand();
    }

    @Override
    public List<AccessLog.Entry> getLogs() {
        checkAccess("View admin logs");
        return realService.getLogs();
    }

    /** Lets the call go on only for an administrator. The real service is created on the first allowed call. */
    private void checkAccess(String action) {
        String adminName = authorizeAdmin(action);
        AccessLog.add(adminName, action, true);
        if (realService == null) {
            realService = new RealAdminService(adminName);
        }
    }

    /** For the endpoints outside AdminService (see AdminInterceptor): only a refusal is logged. */
    void requireAdmin(String action) {
        authorizeAdmin(action);
    }

    /** The check itself. Returns the administrator's name. */
    private String authorizeAdmin(String action) {

        // Check whether the user has an existing login session.
        HttpSession session = request.getSession(false);

        if (session == null) {
            throw deny("Not logged in", action,
                    HttpStatus.UNAUTHORIZED, "Please log in first");
        }

        // Get the user ID stored by the backend during login.
        Object userIdAttribute = session.getAttribute("userId");

        if (!(userIdAttribute instanceof String)) {
            throw deny("Not logged in", action,
                    HttpStatus.UNAUTHORIZED, "Invalid or expired session");
        }

        String userId = (String) userIdAttribute;

        // Retrieve the actual user from MongoDB.
        Document user = DatabaseConnection.getInstance()
                .selectById("users", userId);

        if (user == null) {
            throw deny("Deleted account", action,
                    HttpStatus.UNAUTHORIZED, "User account not found");
        }

        // Verify the actual database role, not the session role.
        String role = user.getString("role");

        if (!"ADMIN".equals(role)) {
            throw deny(user.getString("name"), action,
                    HttpStatus.FORBIDDEN, "Administrator access required");
        }

        return user.getString("name");
    }

    /** Logs the refusal and builds the error answer. */
    private ResponseStatusException deny(String who, String action, HttpStatus status, String message) {
        AccessLog.add(who, action, false);
        return new ResponseStatusException(status, message);
    }
}
