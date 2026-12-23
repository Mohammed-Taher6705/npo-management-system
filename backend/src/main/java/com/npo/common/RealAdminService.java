package com.npo.common;

import java.util.List;

import org.bson.Document;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.npo.command.CommandInvoker;
import com.npo.command.DeleteUser;
import com.npo.command.HistoryEntry;
import com.npo.user.Admin;
import com.npo.user.Beneficiary;
import com.npo.user.Donor;
import com.npo.user.User;
import com.npo.user.Volunteer;

/**
 * Proxy pattern: the RealSubject, which does the admin work.
 * Command pattern: the Client. It builds each command and hands it to the invoker.
 * Not public, so the controllers can only reach it through AdminServiceProxy.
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
    public void deleteUser(String userId) {
        Document doc = db.selectById("users", userId);
        if (doc == null) {
            throw notFound("User not found");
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
        return new Admin();
    }

    private static ResponseStatusException notFound(String message) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, message);
    }
}
