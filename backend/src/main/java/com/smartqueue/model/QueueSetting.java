package com.smartqueue.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * Stores global queue configuration such as average service duration in minutes.
 */
@Entity
@Table(name = "queue_settings")
public class QueueSetting {

    @Id
    private Long id = 1L;

    @Column(nullable = false)
    private Integer averageServiceMinutes = 5;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    public QueueSetting() {
    }

    public QueueSetting(Integer averageServiceMinutes) {
        this.id = 1L;
        this.averageServiceMinutes = averageServiceMinutes;
    }

    @PrePersist
    @PreUpdate
    protected void onSave() {
        this.updatedAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public Integer getAverageServiceMinutes() {
        return averageServiceMinutes;
    }

    public void setAverageServiceMinutes(Integer averageServiceMinutes) {
        this.averageServiceMinutes = averageServiceMinutes;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}

