package com.smartqueue.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * Request body used by Admin to update the average service duration.
 */
public class ServiceDurationRequest {

    @NotNull(message = "Average service minutes is required")
    @Min(value = 1, message = "Average service duration must be at least 1 minute")
    @Max(value = 120, message = "Average service duration must be at most 120 minutes")
    private Integer averageServiceMinutes;

    public Integer getAverageServiceMinutes() {
        return averageServiceMinutes;
    }

    public void setAverageServiceMinutes(Integer averageServiceMinutes) {
        this.averageServiceMinutes = averageServiceMinutes;
    }
}

