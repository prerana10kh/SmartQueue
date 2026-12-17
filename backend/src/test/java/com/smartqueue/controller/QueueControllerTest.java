package com.smartqueue.controller;

import com.smartqueue.repository.CustomerRepository;
import com.smartqueue.repository.QueueSettingRepository;
import com.smartqueue.repository.QueueTokenRepository;
import com.smartqueue.repository.TokenHistoryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class QueueControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TokenHistoryRepository historyRepository;

    @Autowired
    private QueueTokenRepository tokenRepository;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private QueueSettingRepository settingRepository;

    @BeforeEach
    void resetDb() {
        historyRepository.deleteAll();
        tokenRepository.deleteAll();
        customerRepository.deleteAll();
        settingRepository.deleteAll();
    }

    @Test
    void testEndToEndRestFlow() throws Exception {
        // 1. Validation rejects blank name
        mockMvc.perform(post("/api/queue/tokens")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\",\"phone\":\"9876543210\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").exists());

        // 2. Register first customer
        mockMvc.perform(post("/api/queue/tokens")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Aarav\",\"phone\":\"9876543210\",\"serviceType\":\"Billing\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("WAITING"))
                .andExpect(jsonPath("$.queuePosition").value(1));

        // 3. Duplicate active token returns 409 Conflict
        mockMvc.perform(post("/api/queue/tokens")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Aarav\",\"phone\":\"9876543210\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.existingTokenNumber").exists());

        // 4. Register second customer
        mockMvc.perform(post("/api/queue/tokens")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Diya\",\"phone\":\"9123456789\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.queuePosition").value(2))
                .andExpect(jsonPath("$.estimatedWaitMinutes").value(5));

        // 5. Admin calls next customer
        mockMvc.perform(post("/api/admin/call-next"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SERVING"))
                .andExpect(jsonPath("$.customerName").value("Aarav"));

        // 6. Live status shows 1 serving and 1 waiting
        mockMvc.perform(get("/api/queue/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentlyServing.customerName").value("Aarav"))
                .andExpect(jsonPath("$.totalWaiting").value(1));

        // 7. Admin updates average service duration to 10 min
        mockMvc.perform(put("/api/admin/settings/service-duration")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"averageServiceMinutes\":10}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.averageServiceMinutes").value(10))
                .andExpect(jsonPath("$.waitingQueue[0].estimatedWaitMinutes").value(10));

        // 8. History endpoint returns lifecycle events
        mockMvc.perform(get("/api/queue/history"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].action").exists());
    }
}

