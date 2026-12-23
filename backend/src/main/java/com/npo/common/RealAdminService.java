package com.npo.common;

import java.util.List;
import java.util.Map;

import org.bson.Document;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.mongodb.client.model.Filters;
import com.npo.command.AssignVolunteer;
import com.npo.command.ChangeEventStatus;
import com.npo.command.CommandInvoker;
import com.npo.command.DeleteUser;
import com.npo.command.DistributeResource;
import com.npo.command.HistoryEntry;
import com.npo.distribution.Distribution;
import com.npo.distribution.DistributionService;
import com.npo.event.Event;
import com.npo.facade.NpoFacade;
import com.npo.user.Admin;
import com.npo.user.Beneficiary;
import com.npo.user.Donor;
import com.npo.user.User;
import com.npo.user.Volunteer;
import com.npo.volunteer.VolunteerTask;

/**
 * Proxy pattern: the RealSubject, which does the admin work.
 * Command pattern: the Client. It builds each command and hands it to the invoker.
 * Not public: code outside common can only reach it through AdminServiceProxy.
 */
class RealAdminService implements AdminService {

    private final DatabaseConnection db = DatabaseConnection.getInstance();
    private final CommandInvoker invoker = CommandInvoker.getInstance();
    private final String adminName;            // saved with every command

    RealAdminService(String adminName) {
        this.adminName = adminName;
    }

    @Override
    public List<Document> getAllUsers() {
        return new Admin().getAllUsers();
    }

    @Override
    public void createAdmin(Admin newAdmin) {
        newAdmin.create();
    }

    @Override
    public void deleteUser(String userId) {
        Document doc = db.selectById("users", userId);
        if (doc == null) {
            throw notFound("User not found");
        }
        if ("ADMIN".equals(doc.getString("role"))
                && db.select("users", Filters.eq("role", "ADMIN")).size() == 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "The last administrator cannot be deleted");
        }
        User user = emptyUser(doc.getString("role"));
        user.read(userId);
        invoker.executeCommand(new DeleteUser(user), adminName);
    }

    @Override
    public void deleteBeneficiary(String beneficiaryId) {
        Document doc = db.selectById("users", beneficiaryId);
        if (doc == null || !"BENEFICIARY".equals(doc.getString("role"))) {
            throw notFound("Beneficiary not found");
        }
        invoker.executeCommand(new DeleteUser(new Beneficiary().read(beneficiaryId)), adminName);
    }

    @Override
    public Event changeEventStatus(String eventId, String status) {
        Event event = new Event().read(eventId);
        if (event == null) {
            throw notFound("Event not found");
        }
        ChangeEventStatus command = new ChangeEventStatus(event, status);
        invoker.executeCommand(command, adminName);
        return command.getEvent();
    }

    // not a command: a deleted event cannot be brought back from the history
    @Override
    public void deleteEvent(String eventId) {
        Event event = new Event().read(eventId);
        if (event == null) {
            throw notFound("Event not found");
        }
        event.delete();
    }

    @Override
    public VolunteerTask assignVolunteer(String taskId, String volunteerId) {
        VolunteerTask task = new VolunteerTask().read(taskId);
        if (task == null) {
            throw notFound("Task not found");
        }
        Document doc = db.selectById("users", volunteerId);
        if (doc == null || !"VOLUNTEER".equals(doc.getString("role"))) {
            throw notFound("Volunteer not found");
        }
        AssignVolunteer command = new AssignVolunteer(task, new Volunteer().read(volunteerId));
        try {
            invoker.executeCommand(command, adminName);
        } catch (IllegalStateException e) {     // already assigned, or unavailable that day
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
        }
        return command.getTask();
    }

    @Override
    public VolunteerTask removeVolunteer(String taskId, String volunteerId) {
        VolunteerTask task = new VolunteerTask().read(taskId);
        if (task == null) {
            throw notFound("Task not found");
        }
        Document doc = db.selectById("users", volunteerId);
        if (doc == null || !"VOLUNTEER".equals(doc.getString("role"))) {
            throw notFound("Volunteer not found");
        }
        task.removeVolunteer(new Volunteer().read(volunteerId));
        return task;
    }

    @Override
    public Distribution distribute(DistributionService distributions, String beneficiaryId, String needId,
                                   String donationId, int quantity) {
        DistributeResource command =
                new DistributeResource(distributions, beneficiaryId, needId, donationId, quantity);
        invoker.executeCommand(command, adminName);
        return command.getDistribution();
    }

    // reading changes nothing, so the two reports need no command
    @Override
    public Map<String, Object> getDashboardStats(NpoFacade facade) {
        return facade.getDashboardStats();
    }

    @Override
    public Map<String, Object> getImpactReport(NpoFacade facade) {
        return facade.getImpactReport();
    }

    @Override
    public List<HistoryEntry> getHistory() {
        return invoker.getHistory();
    }

    @Override
    public HistoryEntry undoLastCommand() {
        return invoker.undoLastCommand();
    }

    @Override
    public List<AccessLog.Entry> getLogs() {
        return AccessLog.getEntries();
    }

    private static User emptyUser(String role) {
        if ("DONOR".equals(role)) return new Donor();
        if ("VOLUNTEER".equals(role)) return new Volunteer();
        if ("BENEFICIARY".equals(role)) return new Beneficiary();
        if ("ADMIN".equals(role)) return new Admin();
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown role: " + role);
    }

    private static ResponseStatusException notFound(String message) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, message);
    }
}
