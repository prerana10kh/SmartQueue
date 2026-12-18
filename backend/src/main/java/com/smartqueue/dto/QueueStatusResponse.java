package com.smartqueue.dto;

import java.util.List;

/**
 * Aggregated live queue status shown on the public Live Queue page and Admin Dashboard.
 */
public class QueueStatusResponse {

    private Long doctorId;
    private String doctorName;
    private String specialization;
    private TokenResponse currentlyServing;
    private List<TokenResponse> waitingQueue;
    private List<TokenResponse> skippedTokens;
    private List<TokenResponse> completedTokens;
    private int totalWaiting;
    private int totalCompleted;
    private int totalSkipped;
    private int averageServiceMinutes;

    public Long getDoctorId() {
        return doctorId;
    }

    public void setDoctorId(Long doctorId) {
        this.doctorId = doctorId;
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

    public TokenResponse getCurrentlyServing() {
        return currentlyServing;
    }

    public void setCurrentlyServing(TokenResponse currentlyServing) {
        this.currentlyServing = currentlyServing;
    }

    public List<TokenResponse> getWaitingQueue() {
        return waitingQueue;
    }

    public void setWaitingQueue(List<TokenResponse> waitingQueue) {
        this.waitingQueue = waitingQueue;
    }

    public List<TokenResponse> getSkippedTokens() {
        return skippedTokens;
    }

    public void setSkippedTokens(List<TokenResponse> skippedTokens) {
        this.skippedTokens = skippedTokens;
    }

    public List<TokenResponse> getCompletedTokens() {
        return completedTokens;
    }

    public void setCompletedTokens(List<TokenResponse> completedTokens) {
        this.completedTokens = completedTokens;
    }

    public int getTotalWaiting() {
        return totalWaiting;
    }

    public void setTotalWaiting(int totalWaiting) {
        this.totalWaiting = totalWaiting;
    }

    public int getTotalCompleted() {
        return totalCompleted;
    }

    public void setTotalCompleted(int totalCompleted) {
        this.totalCompleted = totalCompleted;
    }

    public int getTotalSkipped() {
        return totalSkipped;
    }

    public void setTotalSkipped(int totalSkipped) {
        this.totalSkipped = totalSkipped;
    }

    public int getAverageServiceMinutes() {
        return averageServiceMinutes;
    }

    public void setAverageServiceMinutes(int averageServiceMinutes) {
        this.averageServiceMinutes = averageServiceMinutes;
    }
}

