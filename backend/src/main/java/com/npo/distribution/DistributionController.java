package com.npo.distribution;

import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.bson.Document;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.ResponseEntity;

import com.mongodb.client.model.Filters;
import com.npo.common.AdminService;
import com.npo.common.AdminServiceProxy;
import com.npo.common.DatabaseConnection;

@RestController
@RequestMapping("/api/distributions")
@CrossOrigin(origins = "http://localhost:5173", allowCredentials = "true")
public class DistributionController {

    private final DistributionService service;

    public DistributionController(DistributionService service) {
        this.service = service;
    }

    public record DistributionRequest(
            String beneficiaryId,
            String needId,
            String donationId,
            int quantity) {
    }

    // Create a distribution (admin only; it can be undone)
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Distribution distribute(
            @RequestBody DistributionRequest request,
            HttpServletRequest httpRequest) {

        AdminService admin = new AdminServiceProxy(httpRequest);

        return admin.distribute(
                service,
                request.beneficiaryId(),
                request.needId(),
                request.donationId(),
                request.quantity()
        );
    }

    // List all distributions
    @GetMapping
    public List<Distribution> listDistributions() {

        List<Distribution> result = new ArrayList<>();

        for (Document doc : DatabaseConnection.getInstance()
                .select("distributions", Filters.empty())) {

            Distribution distribution = new Distribution().read(
                    doc.getObjectId("_id").toHexString()
            );

            if (distribution != null) {
                result.add(distribution);
            }
        }

        return result;
    }

    // Get a specific distribution
    @GetMapping("/{id}")
    public Distribution getDistribution(
            @PathVariable String id) {

        Distribution distribution = new Distribution().read(id);

        if (distribution == null) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Distribution not found"
            );
        }

        return distribution;
    }

    // Check remaining donation stock
    @GetMapping("/available/{donationId}")
    public Map<String, Object> availableQuantity(
            @PathVariable String donationId) {

        return Map.of(
                "donationId", donationId,
                "availableQuantity",
                service.getAvailableQuantity(donationId)
        );
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, String> invalidRequest(
            IllegalArgumentException e) {

        return Map.of("error", e.getMessage());
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<Map<String, String>> invalidState(
            IllegalStateException e) {

        if (e.getCause() != null) {
            return ResponseEntity
                    .status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of(
                            "error",
                            "Distribution requires verification"
                    ));
        }

        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(Map.of("error", e.getMessage()));
    }
}
