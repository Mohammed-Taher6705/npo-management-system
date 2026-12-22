
package com.npo.command;

import org.bson.Document;

import com.npo.common.DatabaseConnection;
import com.npo.user.User;

public class DeleteUser implements Command {

    private User user;
    private Document deletedUser;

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

        // Delete the user from MongoDB.
        if (!db.delete("users", user.getId())) {
            deletedUser = null;
            throw new IllegalStateException("Could not delete user");
        }
    }

    @Override
    public void undo() {

        if (deletedUser == null) {
            throw new IllegalStateException("No deleted user to restore");
        }

        // Restore the original document, including its original ID.
        DatabaseConnection.getInstance()
                .getCollection("users")
                .insertOne(new Document(deletedUser));

        deletedUser = null;
    }
}
