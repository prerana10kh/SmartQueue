package com.smartqueue.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * Represents a doctor with a specialization and an independent queue sequence.
 */
@Entity
@Table(name = "doctors")
public class Doctor {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, length = 100)
    private String specialization;

    /**
     * Tracks the next sequential token number specifically for this doctor.
     */
    @Column(nullable = false)
    private Integer nextTokenSequence = 1;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public Doctor() {
    }

    public Doctor(String name, String specialization) {
        this.name = name;
        this.specialization = specialization;
        this.nextTokenSequence = 1;
    }

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getSpecialization() {
        return specialization;
    }

    public void setSpecialization(String specialization) {
        this.specialization = specialization;
    }

    public Integer getNextTokenSequence() {
        return nextTokenSequence;
    }

    public void setNextTokenSequence(Integer nextTokenSequence) {
        this.nextTokenSequence = nextTokenSequence;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}

