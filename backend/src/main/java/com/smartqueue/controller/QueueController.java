package com.smartqueue.controller;

import com.smartqueue.dto.*;
import com.smartqueue.service.QueueService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST endpoints for patient and public doctor-wise queue operations.
 */
@RestController
@RequestMapping("/api/queue")
public class QueueController {

    private final QueueService queueService;

    public QueueController(QueueService queueService) {
        this.queueService = queueService;
    }

    /**
     * Lists all distinct specializations available for patients to choose from.
     */
    @GetMapping("/specializations")
    public ResponseEntity<List<String>> getSpecializations() {
        return ResponseEntity.ok(queueService.getAllSpecializations());
    }

    /**
     * Lists doctors, optionally filtered by specialization.
     */
    @GetMapping("/doctors")
    public ResponseEntity<List<DoctorResponse>> getDoctors(
            @RequestParam(required = false) String specialization) {
        return ResponseEntity.ok(queueService.getDoctors(specialization));
    }

    /**
     * Registers a patient and generates a unique virtual queue token for the selected doctor.
     */
    @PostMapping("/tokens")
    public ResponseEntity<TokenResponse> generateToken(@Valid @RequestBody TokenRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(queueService.registerAndGenerateToken(request));
    }

    /**
     * Fetches live details for a specific token by token number (e.g., D1-001).
     */
    @GetMapping("/tokens/{tokenNumber}")
    public ResponseEntity<TokenResponse> getToken(@PathVariable String tokenNumber) {
        return ResponseEntity.ok(queueService.getTokenByNumber(tokenNumber));
    }

    /**
     * Looks up the most recent token for a patient by phone number.
     */
    @GetMapping("/tokens/by-phone")
    public ResponseEntity<TokenResponse> getTokenByPhone(@RequestParam String phone) {
        return ResponseEntity.ok(queueService.getLatestTokenByPhone(phone));
    }

    /**
     * Requests a Smart Rejoin for a patient whose token was marked SKIPPED.
     */
    @PostMapping("/tokens/{tokenNumber}/rejoin")
    public ResponseEntity<TokenResponse> rejoinQueue(@PathVariable String tokenNumber) {
        return ResponseEntity.ok(queueService.rejoinQueue(tokenNumber));
    }

    /**
     * Returns the live queue status for a specific doctor (or first doctor if omitted).
     */
    @GetMapping("/status")
    public ResponseEntity<QueueStatusResponse> getLiveStatus(
            @RequestParam(required = false) Long doctorId) {
        return ResponseEntity.ok(queueService.getLiveQueueStatus(doctorId));
    }

    /**
     * Returns token activity history (all recent events or filtered by tokenNumber).
     */
    @GetMapping("/history")
    public ResponseEntity<List<TokenHistoryResponse>> getHistory(
            @RequestParam(required = false) String tokenNumber) {
        return ResponseEntity.ok(queueService.getTokenHistory(tokenNumber));
    }
}
