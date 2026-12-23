package com.npo.distribution;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.npo.user.Admin;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class DistributionControllerTest {

    private DistributionService service;
    private MockMvc mockMvc;
    private Admin admin;

    private static final String REQUEST = """
            {
                "beneficiaryId": "beneficiary-id",
                "needId": "need-id",
                "donationId": "donation-id",
                "quantity": 10
            }
            """;

    @BeforeEach
    void setUp() {

        service = mock(DistributionService.class);

        mockMvc = MockMvcBuilders
                .standaloneSetup(
                        new DistributionController(service))
                .build();

        // only an admin may distribute, so the requests carry an admin session
        admin = new Admin("Test Admin", "dist" + System.nanoTime() + "@test.org", "0100", "secret", "EMAIL");
        admin.create();
    }

    @AfterEach
    void cleanUp() {
        admin.delete();
    }

    @Test
    void duplicateDistributionReturnsConflict() throws Exception {

        when(service.distribute(
                anyString(), anyString(),
                anyString(), anyInt()))
                .thenThrow(new IllegalStateException(
                        "Need is not open"));

        mockMvc.perform(post("/api/distributions")
                        .sessionAttr("userId", admin.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(REQUEST))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error")
                        .value("Need is not open"));
    }

    @Test
    void insufficientInventoryReturnsConflict() throws Exception {

        when(service.distribute(
                anyString(), anyString(),
                anyString(), anyInt()))
                .thenThrow(new IllegalStateException(
                        "Insufficient available quantity"));

        mockMvc.perform(post("/api/distributions")
                        .sessionAttr("userId", admin.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(REQUEST))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error")
                        .value("Insufficient available quantity"));
    }
}