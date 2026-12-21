package com.npo.facade;

import java.util.Map;

import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes the NPO Facade operations through REST endpoints.
 */
@RestController
@RequestMapping("/api/facade")
@CrossOrigin(origins = "http://localhost:5173")
public class FacadeController {

    private final NpoFacade facade;

    public FacadeController(NpoFacade facade) {
        this.facade = facade;
    }

    // Dashboard statistics
    @GetMapping("/dashboard")
    public Map<String, Object> getDashboardStats() {
        return facade.getDashboardStats();
    }

    // Impact report
    @GetMapping("/impact")
    public Map<String, Object> getImpactReport() {
        return facade.getImpactReport();
    }
}