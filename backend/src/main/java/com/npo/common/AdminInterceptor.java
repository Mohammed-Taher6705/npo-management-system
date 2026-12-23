package com.npo.common;

import java.util.Map;

import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

/**
 * Runs before every controller method that WebConfig lists and asks the protection proxy
 * whether the caller is an administrator, so no endpoint can be used without logging in.
 * A logged-in user may still read and edit their own account.
 */
public class AdminInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        boolean corsCheck = "OPTIONS".equals(request.getMethod());     // sent by the browser itself, without cookies
        if (!corsCheck && !isOwnAccount(request)) {
            new AdminServiceProxy(request).requireAdmin(request.getMethod() + " " + request.getRequestURI());
        }
        return true;
    }

    /** /api/users/{id}/... where {id} is the logged-in user. Deleting an account stays with the admins. */
    private static boolean isOwnAccount(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        Object variables = request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE);
        if (session == null || !(variables instanceof Map) || "DELETE".equals(request.getMethod())
                || !request.getRequestURI().startsWith("/api/users/")) {
            return false;
        }
        Object id = ((Map<?, ?>) variables).get("id");
        return id != null && id.equals(session.getAttribute("userId"));
    }
}
