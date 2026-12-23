package com.npo.common;

import java.util.List;

import org.bson.Document;

import com.npo.command.HistoryEntry;

/**
 * Proxy pattern: the Subject. The operations only an administrator may use.
 * AdminServiceProxy and RealAdminService both implement it.
 */
public interface AdminService {

    List<Document> getAllUsers();

    void deleteUser(String userId);

    void deleteBeneficiary(String beneficiaryId);

    List<HistoryEntry> getHistory();

    HistoryEntry undoLastCommand();

    List<AccessLog.Entry> getLogs();
}
