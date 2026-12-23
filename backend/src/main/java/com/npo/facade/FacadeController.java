package com.npo.facade;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;

import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.npo.common.AdminService;
import com.npo.common.AdminServiceProxy;

/**
 * Exposes the NPO Facade operations through REST endpoints.
 * The reports are for administrators, so they are asked for through the admin proxy.
 */
@RestController
@RequestMapping("/api/facade")
@CrossOrigin(origins = "http://localhost:5173", allowCredentials = "true")
public class FacadeController {

    private final NpoFacade facade;

    public FacadeController(NpoFacade facade) {
        this.facade = facade;
    }

    // Dashboard statistics
    @GetMapping("/dashboard")
    public Map<String, Object> getDashboardStats(HttpServletRequest request) {
        AdminService admin = new AdminServiceProxy(request);
        return admin.getDashboardStats(facade);
    }

    // Impact report
    @GetMapping("/impact")
    public Map<String, Object> getImpactReport(HttpServletRequest request) {
        AdminService admin = new AdminServiceProxy(request);
        return admin.getImpactReport(facade);
    }
}