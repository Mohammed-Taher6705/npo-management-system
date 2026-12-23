package com.npo.command;

import java.util.ArrayList;
import java.util.List;

import org.bson.Document;

import com.mongodb.client.model.Filters;
import com.npo.beneficiary.Need;
import com.npo.common.DatabaseConnection;
import com.npo.user.Beneficiary;
import com.npo.user.Donor;
import com.npo.user.User;
import com.npo.user.Volunteer;

public class DeleteUser implements Command {

    private User user;
    private Document deletedUser;
    private List<Document> deletedNeeds = new ArrayList<>();
    private List<Document> userEvents = new ArrayList<>();     // events that list the user
    private List<Document> userTasks = new ArrayList<>();      // tasks the user is assigned to

    public DeleteUser(User user) {
        this.user = user;
    }

    @Override
    public void execute() {

        if (user == null || user.getId() == null) {
            throw new IllegalArgumentException("Invalid user");
        }

        DatabaseConnection db = DatabaseConnection.getInstance();

        // Save the complete user document before deleting it.
        deletedUser = db.selectById("users", user.getId());

        if (deletedUser == null) {
            throw new IllegalStateException("User not found");
        }

        // A beneficiary's needs are deleted with the account, so save them too.
        deletedNeeds = new ArrayList<>();
        if (user instanceof Beneficiary) {
            for (Need need : ((Beneficiary) user).getNeeds()) {
                deletedNeeds.add(db.selectById("needs", need.getId()));
            }
        }

        // The next save of an event or task drops a deleted account from its lists.
        userEvents = db.select("events", Filters.or(
                Filters.eq("registrations.userId", user.getId()),
                Filters.eq("waitingList.userId", user.getId())));
        userTasks = db.select("volunteerTasks", Filters.eq("volunteerIds", user.getId()));

        user.delete();
    }

    @Override
    public void undo() {

        if (deletedUser == null) {
            throw new IllegalStateException("No deleted user to restore");
        }

        DatabaseConnection db = DatabaseConnection.getInstance();

        // Only what is still missing is written, so an undo that stopped half way can be run again.
        if (db.selectById("users", user.getId()) == null) {
            // Emails are used to log in: someone may have registered with this one in the meantime.
            if (!db.select("users", Filters.eq("email", deletedUser.getString("email"))).isEmpty()) {
                throw new IllegalStateException("Cannot restore " + user.getName()
                        + ": the email is now used by another account");
            }
            // Restore the original documents, including their original IDs.
            db.getCollection("users").insertOne(new Document(deletedUser));
        }
        for (Document need : deletedNeeds) {
            if (db.selectById("needs", need.getObjectId("_id").toHexString()) == null) {
                db.getCollection("needs").insertOne(new Document(need));
            }
        }
        restoreRegistrations(db);
        restoreAssignments(db);

        // Donations or hours may have changed while the account was gone.
        if (user instanceof Donor) {
            new Donor().read(user.getId()).refreshTotal();
        } else if (user instanceof Volunteer) {
            new Volunteer().read(user.getId()).refreshHours();
        }

        deletedUser = null;
    }

    private void restoreRegistrations(DatabaseConnection db) {
        for (Document before : userEvents) {
            String eventId = before.getObjectId("_id").toHexString();
            Document event = db.selectById("events", eventId);
            if (event == null) {
                continue;                               // the event was deleted since
            }
            List<Document> registrations = event.getList("registrations", Document.class, new ArrayList<>());
            List<Document> waitingList = event.getList("waitingList", Document.class, new ArrayList<>());
            if (positionIn(registrations) >= 0 || positionIn(waitingList) >= 0) {
                continue;                               // the event was not saved in between
            }

            List<Document> seats = before.getList("registrations", Document.class, new ArrayList<>());
            List<Document> waiting = before.getList("waitingList", Document.class, new ArrayList<>());
            int seat = positionIn(seats);
            if (seat < 0) {
                int place = positionIn(waiting);
                waitingList.add(Math.min(place, waitingList.size()), waiting.get(place));
            } else if (registrations.size() < event.getInteger("capacity")) {
                registrations.add(seats.get(seat));
            } else {
                waitingList.add(0, seats.get(seat));    // the seat was taken: first in line
            }
            db.update("events", eventId,
                    new Document("registrations", registrations).append("waitingList", waitingList));
        }
    }

    /** Where the deleted user is in a list of registrations, or -1. */
    private int positionIn(List<Document> entries) {
        for (int i = 0; i < entries.size(); i++) {
            if (user.getId().equals(entries.get(i).getString("userId"))) {
                return i;
            }
        }
        return -1;
    }

    private void restoreAssignments(DatabaseConnection db) {
        for (Document before : userTasks) {
            String taskId = before.getObjectId("_id").toHexString();
            Document task = db.selectById("volunteerTasks", taskId);
            if (task == null) {
                continue;                               // the task was deleted since
            }
            List<String> volunteerIds = task.getList("volunteerIds", String.class);
            if (!volunteerIds.contains(user.getId())) {
                volunteerIds.add(user.getId());
                db.update("volunteerTasks", taskId, new Document("volunteerIds", volunteerIds));
            }
        }
    }

    @Override
    public String describe() {
        String text = "Deleted " + user.getRole().toLowerCase() + " account '" + user.getName() + "'";
        if (!deletedNeeds.isEmpty()) {
            text += " with " + deletedNeeds.size() + " need(s)";
        }
        return text;
    }
}
