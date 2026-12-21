package com.npo.distribution;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class DistributionControllerTest {

    private DistributionService service;
    private MockMvc mockMvc;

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
    }

    @Test
    void duplicateDistributionReturnsConflict() throws Exception {

        when(service.distribute(
                anyString(), anyString(),
                anyString(), anyInt()))
                .thenThrow(new IllegalStateException(
                        "Need is not open"));

        mockMvc.perform(post("/api/distributions")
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
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(REQUEST))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error")
                        .value("Insufficient available quantity"));
    }
}