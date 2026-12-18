package com.smartqueue.dto;

import com.smartqueue.model.TokenStatus;
import java.time.LocalDateTime;

/**
 * Response DTO representing a single event in a token's lifecycle history.
 */
public class TokenHistoryResponse {

    private Long id;
    private String tokenNumber;
    private String doctorName;
    private String specialization;
    private String customerName;
    private String action;
    private TokenStatus statusAfter;
    private String notes;
    private LocalDateTime eventTime;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getTokenNumber() {
        return tokenNumber;
    }

    public void setTokenNumber(String tokenNumber) {
        this.tokenNumber = tokenNumber;
    }

    public String getDoctorName() {
        return doctorName;
    }

    public void setDoctorName(String doctorName) {
        this.doctorName = doctorName;
    }

    public String getSpecialization() {
        return specialization;
    }

    public void setSpecialization(String specialization) {
        this.specialization = specialization;
    }

    public String getCustomerName() {
        return customerName;
    }

    public void setCustomerName(String customerName) {
        this.customerName = customerName;
    }

    public String getAction() {
        return action;
    }

    public void setAction(String action) {
        this.action = action;
    }

    public TokenStatus getStatusAfter() {
        return statusAfter;
    }

    public void setStatusAfter(TokenStatus statusAfter) {
        this.statusAfter = statusAfter;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public LocalDateTime getEventTime() {
        return eventTime;
    }

    public void setEventTime(LocalDateTime eventTime) {
        this.eventTime = eventTime;
    }
}

