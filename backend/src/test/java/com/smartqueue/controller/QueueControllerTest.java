package com.smartqueue.controller;

import com.smartqueue.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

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
    private DoctorRepository doctorRepository;

    @Autowired
    private QueueSettingRepository settingRepository;

    @BeforeEach
    void resetDb() {
        historyRepository.deleteAll();
        tokenRepository.deleteAll();
        customerRepository.deleteAll();
        doctorRepository.deleteAll();
        settingRepository.deleteAll();
    }

    @Test
    void testEndToEndDoctorWiseRestFlow() throws Exception {
        // 1. Admin adds a doctor
        MvcResult docResult = mockMvc.perform(post("/api/admin/doctors")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Dr. Meera Nair\",\"specialization\":\"Cardiology\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Dr. Meera Nair"))
                .andExpect(jsonPath("$.specialization").value("Cardiology"))
                .andReturn();

        String body = docResult.getResponse().getContentAsString();
        Long doctorId = Long.parseLong(body.replaceAll(".*\"id\":(\\d+).*", "$1"));

        // 2. Patient fetches specializations & doctors
        mockMvc.perform(get("/api/queue/specializations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0]").value("Cardiology"));

        mockMvc.perform(get("/api/queue/doctors").param("specialization", "Cardiology"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Dr. Meera Nair"));

        // 3. Validation rejects blank patient name
        mockMvc.perform(post("/api/queue/tokens")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"doctorId\":" + doctorId + ",\"name\":\"\",\"phone\":\"9876543210\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").exists());

        // 4. Register first patient for the selected doctor
        mockMvc.perform(post("/api/queue/tokens")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"doctorId\":" + doctorId + ",\"name\":\"Aarav\",\"phone\":\"9876543210\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("WAITING"))
                .andExpect(jsonPath("$.queuePosition").value(1))
                .andExpect(jsonPath("$.doctorName").value("Dr. Meera Nair"));

        // 5. Duplicate active token for same doctor returns 409 Conflict
        mockMvc.perform(post("/api/queue/tokens")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"doctorId\":" + doctorId + ",\"name\":\"Aarav\",\"phone\":\"9876543210\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.existingTokenNumber").exists());

        // 6. Register second patient for same doctor
        mockMvc.perform(post("/api/queue/tokens")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"doctorId\":" + doctorId + ",\"name\":\"Diya\",\"phone\":\"9123456789\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.queuePosition").value(2))
                .andExpect(jsonPath("$.estimatedWaitMinutes").value(5));

        // 7. Admin calls next patient for that doctor
        mockMvc.perform(post("/api/admin/call-next").param("doctorId", String.valueOf(doctorId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SERVING"))
                .andExpect(jsonPath("$.customerName").value("Aarav"));

        // 8. Live status for that doctor shows 1 serving and 1 waiting
        mockMvc.perform(get("/api/queue/status").param("doctorId", String.valueOf(doctorId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.doctorName").value("Dr. Meera Nair"))
                .andExpect(jsonPath("$.currentlyServing.customerName").value("Aarav"))
                .andExpect(jsonPath("$.totalWaiting").value(1));

        // 9. Admin updates service duration -> recalculates waiting time
        mockMvc.perform(put("/api/admin/settings/service-duration")
                        .param("doctorId", String.valueOf(doctorId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"averageServiceMinutes\":10}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.averageServiceMinutes").value(10))
                .andExpect(jsonPath("$.waitingQueue[0].estimatedWaitMinutes").value(10));

        // 10. History endpoint returns events with doctor info
        mockMvc.perform(get("/api/queue/history"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].doctorName").value("Dr. Meera Nair"));

        // 11. Phone lookup, skip waiting token, smart rejoin, and complete REST endpoints
        mockMvc.perform(get("/api/queue/tokens/by-phone").param("phone", "9876543210"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customerName").value("Aarav"));

        mockMvc.perform(post("/api/admin/tokens/D" + doctorId + "-002/skip"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SKIPPED"));

        mockMvc.perform(post("/api/queue/tokens/D" + doctorId + "-002/rejoin"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("WAITING"))
                .andExpect(jsonPath("$.rejoinCount").value(1));

        mockMvc.perform(post("/api/admin/tokens/D" + doctorId + "-001/complete"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        // 12. Missing/invalid query parameters return clean 400 JSON errors
        mockMvc.perform(post("/api/admin/call-next"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").exists());

        mockMvc.perform(get("/api/queue/status").param("doctorId", "notanumber"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").exists());
    }
}
