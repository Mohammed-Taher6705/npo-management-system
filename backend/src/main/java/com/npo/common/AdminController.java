package com.npo.common;

import jakarta.servlet.http.HttpServletRequest;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.npo.command.HistoryEntry;

/**
 * Controller (MVC) for the admin pages: the command history, undo and the proxy's log.
 * View: React AdminHistory and AdminLogs.
 */
@RestController
@RequestMapping("/api/admin")
@CrossOrigin(origins = "http://localhost:5173", allowCredentials = "true")
public class AdminController {

    // GET /api/admin/history   (newest first)
    @GetMapping("/history")
    public List<Map<String, Object>> history(HttpServletRequest request) {
        AdminService admin = new AdminServiceProxy(request);
        List<Map<String, Object>> result = new ArrayList<>();
        for (HistoryEntry entry : admin.getHistory()) {
            result.add(toResponse(entry));
        }
        return result;
    }

    // POST /api/admin/undo   (undoes the newest command and returns it)
    @PostMapping("/undo")
    public Map<String, Object> undo(HttpServletRequest request) {
        AdminService admin = new AdminServiceProxy(request);
        return toResponse(admin.undoLastCommand());
    }

    // GET /api/admin/logs   (newest first)
    @GetMapping("/logs")
    public List<AccessLog.Entry> logs(HttpServletRequest request) {
        AdminService admin = new AdminServiceProxy(request);
        return admin.getLogs();
    }

    private static Map<String, Object> toResponse(HistoryEntry entry) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", entry.id());
        out.put("executedAt", entry.executedAt());
        out.put("command", entry.command().getClass().getSimpleName());
        out.put("description", entry.description());
        out.put("executedBy", entry.executedBy());
        return out;
    }

    /** Nothing to undo, or the change can no longer be taken back. */
    @ExceptionHandler(IllegalStateException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public String cannotUndo(IllegalStateException e) {
        return e.getMessage();
    }
}
