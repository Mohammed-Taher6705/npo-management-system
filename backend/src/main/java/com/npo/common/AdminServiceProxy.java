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
        return checkAccess("View all users").getAllUsers();
    }

    @Override
    public void deleteUser(String userId) {
        checkAccess("Delete user").deleteUser(userId);
    }

    @Override
    public void deleteBeneficiary(String beneficiaryId) {
        checkAccess("Delete beneficiary").deleteBeneficiary(beneficiaryId);
    }

    @Override
    public Event changeEventStatus(String eventId, String status) {
        return checkAccess("Change event status").changeEventStatus(eventId, status);
    }

    @Override
    public VolunteerTask assignVolunteer(String taskId, String volunteerId) {
        return checkAccess("Assign volunteer").assignVolunteer(taskId, volunteerId);
    }

    @Override
    public Distribution distribute(DistributionService distributions, String beneficiaryId, String needId,
                                   String donationId, int quantity) {
        return checkAccess("Distribute donation")
                .distribute(distributions, beneficiaryId, needId, donationId, quantity);
    }

    @Override
    public Map<String, Object> getDashboardStats(NpoFacade facade) {
        return checkAccess("View dashboard").getDashboardStats(facade);
    }

    @Override
    public Map<String, Object> getImpactReport(NpoFacade facade) {
        return checkAccess("View impact report").getImpactReport(facade);
    }

    @Override
    public List<HistoryEntry> getHistory() {
        return checkAccess("View command history").getHistory();
    }

    @Override
    public HistoryEntry undoLastCommand() {
        return checkAccess("Undo last command").undoLastCommand();
    }

    @Override
    public List<AccessLog.Entry> getLogs() {
        return checkAccess("View admin logs").getLogs();
    }

    /** The real service is only handed out after the check passes. */
    private AdminService checkAccess(String action) {
        String adminName = authorizeAdmin(action);
        if (realService == null) {
            realService = new RealAdminService(adminName);
        }
        return realService;
    }

    /** The check on its own. Returns the administrator's name. */
    public String authorizeAdmin(String action) {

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

        AccessLog.add(user.getString("name"), action, true);
        return user.getString("name");
    }

    /** Logs the refusal and builds the error answer. */
    private ResponseStatusException deny(String who, String action, HttpStatus status, String message) {
        AccessLog.add(who, action, false);
        return new ResponseStatusException(status, message);
    }
}
