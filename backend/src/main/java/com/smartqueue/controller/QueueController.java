package com.smartqueue.controller;

import com.smartqueue.dto.QueueStatusResponse;
import com.smartqueue.dto.TokenHistoryResponse;
import com.smartqueue.dto.TokenRequest;
import com.smartqueue.dto.TokenResponse;
import com.smartqueue.service.QueueService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST endpoints for customer and public queue operations.
 */
@RestController
@RequestMapping("/api/queue")
public class QueueController {

    private final QueueService queueService;

    public QueueController(QueueService queueService) {
        this.queueService = queueService;
    }

    /**
     * Registers a customer and generates a unique virtual queue token.
     */
    @PostMapping("/tokens")
    public ResponseEntity<TokenResponse> generateToken(@Valid @RequestBody TokenRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(queueService.registerAndGenerateToken(request));
    }

    /**
     * Fetches live details for a specific token by token number (e.g., SQ-001).
     */
    @GetMapping("/tokens/{tokenNumber}")
    public ResponseEntity<TokenResponse> getToken(@PathVariable String tokenNumber) {
        return ResponseEntity.ok(queueService.getTokenByNumber(tokenNumber));
    }

    /**
     * Looks up the most recent token for a customer by phone number.
     */
    @GetMapping("/tokens/by-phone")
    public ResponseEntity<TokenResponse> getTokenByPhone(@RequestParam String phone) {
        return ResponseEntity.ok(queueService.getLatestTokenByPhone(phone));
    }

    /**
     * Requests a Smart Rejoin for a customer whose token was marked SKIPPED.
     */
    @PostMapping("/tokens/{tokenNumber}/rejoin")
    public ResponseEntity<TokenResponse> rejoinQueue(@PathVariable String tokenNumber) {
        return ResponseEntity.ok(queueService.rejoinQueue(tokenNumber));
    }

    /**
     * Returns the live queue status: currently serving token, waiting list, and ETA metrics.
     */
    @GetMapping("/status")
    public ResponseEntity<QueueStatusResponse> getLiveStatus() {
        return ResponseEntity.ok(queueService.getLiveQueueStatus());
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

