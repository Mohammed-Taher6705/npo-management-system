
package com.npo.common;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import org.bson.Document;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/**
 * Protection Proxy:
 * Checks whether the current session belongs to an administrator
 * before allowing access to sensitive operations.
 */
public class AdminServiceProxy {

    public void authorizeAdmin(HttpServletRequest request) {

        // Check whether the user has an existing login session.
        HttpSession session = request.getSession(false);

        if (session == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Please log in first"
            );
        }

        // Get the user ID stored by the backend during login.
        Object userIdAttribute = session.getAttribute("userId");

        if (!(userIdAttribute instanceof String)) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Invalid or expired session"
            );
        }

        String userId = (String) userIdAttribute;

        // Retrieve the actual user from MongoDB.
        Document user = DatabaseConnection.getInstance()
                .selectById("users", userId);

        if (user == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "User account not found"
            );
        }

        // Verify the actual database role, not the session role.
        String role = user.getString("role");

        if (!"ADMIN".equals(role)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Administrator access required"
            );
        }
    }
}
