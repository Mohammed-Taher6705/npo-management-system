package com.npo.common;

import java.util.List;
import java.util.Map;

import org.bson.Document;

import com.npo.command.HistoryEntry;
import com.npo.distribution.Distribution;
import com.npo.distribution.DistributionService;
import com.npo.event.Event;
import com.npo.facade.NpoFacade;
import com.npo.user.Admin;
import com.npo.volunteer.VolunteerTask;

/**
 * Proxy pattern: the Subject. The operations only an administrator may use.
 * AdminServiceProxy and RealAdminService both implement it.
 */
public interface AdminService {

    List<Document> getAllUsers();

    void createAdmin(Admin newAdmin);

    void deleteUser(String userId);

    void deleteBeneficiary(String beneficiaryId);

    Event changeEventStatus(String eventId, String status);

    void deleteEvent(String eventId);

    VolunteerTask assignVolunteer(String taskId, String volunteerId);

    VolunteerTask removeVolunteer(String taskId, String volunteerId);

    Distribution distribute(DistributionService distributions, String beneficiaryId, String needId,
                            String donationId, int quantity);

    Map<String, Object> getDashboardStats(NpoFacade facade);

    Map<String, Object> getImpactReport(NpoFacade facade);

    List<HistoryEntry> getHistory();

    HistoryEntry undoLastCommand();

    List<AccessLog.Entry> getLogs();
}
