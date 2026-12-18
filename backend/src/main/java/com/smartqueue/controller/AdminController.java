package com.smartqueue.controller;

import com.smartqueue.dto.*;
import com.smartqueue.service.QueueService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST endpoints for Admin doctor and doctor-wise queue management operations.
 */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final QueueService queueService;

    public AdminController(QueueService queueService) {
        this.queueService = queueService;
    }

    /**
     * Adds a new doctor with name and specialization.
     */
    @PostMapping("/doctors")
    public ResponseEntity<DoctorResponse> addDoctor(@Valid @RequestBody DoctorRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(queueService.addDoctor(request));
    }

    /**
     * Lists all doctors with their current waiting counts and serving tokens.
     */
    @GetMapping("/doctors")
    public ResponseEntity<List<DoctorResponse>> getAllDoctors() {
        return ResponseEntity.ok(queueService.getDoctors(null));
    }

    /**
     * Returns the queue snapshot for a specific doctor (or first doctor if omitted).
     */
    @GetMapping("/dashboard")
    public ResponseEntity<QueueStatusResponse> getDashboard(
            @RequestParam(required = false) Long doctorId) {
        return ResponseEntity.ok(queueService.getLiveQueueStatus(doctorId));
    }

    /**
     * Calls the next waiting patient specifically in the selected doctor's queue.
     */
    @PostMapping("/call-next")
    public ResponseEntity<TokenResponse> callNext(@RequestParam Long doctorId) {
        return ResponseEntity.ok(queueService.callNextCustomer(doctorId));
    }

    /**
     * Marks a SERVING token as COMPLETED.
     */
    @PostMapping("/tokens/{tokenNumber}/complete")
    public ResponseEntity<TokenResponse> completeToken(@PathVariable String tokenNumber) {
        return ResponseEntity.ok(queueService.completeToken(tokenNumber));
    }

    /**
     * Marks a WAITING or SERVING patient as absent (SKIPPED).
     */
    @PostMapping("/tokens/{tokenNumber}/skip")
    public ResponseEntity<TokenResponse> skipToken(@PathVariable String tokenNumber) {
        return ResponseEntity.ok(queueService.skipToken(tokenNumber));
    }

    /**
     * Updates the average service duration and recalculates all doctors' waiting-time predictions.
     */
    @PutMapping("/settings/service-duration")
    public ResponseEntity<QueueStatusResponse> updateServiceDuration(
            @Valid @RequestBody ServiceDurationRequest request,
            @RequestParam(required = false) Long doctorId) {
        return ResponseEntity.ok(
                queueService.updateAverageServiceDuration(request.getAverageServiceMinutes(), doctorId)
        );
    }
}
