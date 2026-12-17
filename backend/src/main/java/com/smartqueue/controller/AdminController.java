package com.smartqueue.controller;

import com.smartqueue.dto.QueueStatusResponse;
import com.smartqueue.dto.ServiceDurationRequest;
import com.smartqueue.dto.TokenResponse;
import com.smartqueue.service.QueueService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * REST endpoints for Admin queue management operations.
 */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final QueueService queueService;

    public AdminController(QueueService queueService) {
        this.queueService = queueService;
    }

    /**
     * Returns the full queue snapshot for the Admin Dashboard.
     */
    @GetMapping("/dashboard")
    public ResponseEntity<QueueStatusResponse> getDashboard() {
        return ResponseEntity.ok(queueService.getLiveQueueStatus());
    }

    /**
     * Calls the next waiting customer to the service counter.
     */
    @PostMapping("/call-next")
    public ResponseEntity<TokenResponse> callNext() {
        return ResponseEntity.ok(queueService.callNextCustomer());
    }

    /**
     * Marks a SERVING token as COMPLETED.
     */
    @PostMapping("/tokens/{tokenNumber}/complete")
    public ResponseEntity<TokenResponse> completeToken(@PathVariable String tokenNumber) {
        return ResponseEntity.ok(queueService.completeToken(tokenNumber));
    }

    /**
     * Marks a WAITING or SERVING customer as absent (SKIPPED).
     */
    @PostMapping("/tokens/{tokenNumber}/skip")
    public ResponseEntity<TokenResponse> skipToken(@PathVariable String tokenNumber) {
        return ResponseEntity.ok(queueService.skipToken(tokenNumber));
    }

    /**
     * Updates the average service duration and recalculates all waiting-time predictions.
     */
    @PutMapping("/settings/service-duration")
    public ResponseEntity<QueueStatusResponse> updateServiceDuration(
            @Valid @RequestBody ServiceDurationRequest request) {
        return ResponseEntity.ok(
                queueService.updateAverageServiceDuration(request.getAverageServiceMinutes())
        );
    }
}

