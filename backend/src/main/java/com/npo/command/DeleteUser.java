package com.npo.command;

import java.util.ArrayList;
import java.util.List;

import org.bson.Document;

import com.mongodb.client.model.Filters;
import com.npo.beneficiary.Need;
import com.npo.common.DatabaseConnection;
import com.npo.user.Beneficiary;
import com.npo.user.User;

public class DeleteUser implements Command {

    private User user;
    private Document deletedUser;
    private List<Document> deletedNeeds = new ArrayList<>();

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

        user.delete();
    }

    @Override
    public void undo() {

        if (deletedUser == null) {
            throw new IllegalStateException("No deleted user to restore");
        }

        DatabaseConnection db = DatabaseConnection.getInstance();

        // Emails are used to log in: someone may have registered with this one in the meantime.
        if (!db.select("users", Filters.eq("email", deletedUser.getString("email"))).isEmpty()) {
            throw new IllegalStateException("Cannot restore " + user.getName()
                    + ": the email is now used by another account");
        }

        // Restore the original documents, including their original IDs.
        db.getCollection("users").insertOne(new Document(deletedUser));
        for (Document need : deletedNeeds) {
            db.getCollection("needs").insertOne(new Document(need));
        }

        deletedUser = null;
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
