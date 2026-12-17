package com.smartqueue.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * Audit log entry capturing every state change for a queue token.
 */
@Entity
@Table(name = "token_history")
public class TokenHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "token_id", nullable = false)
    private QueueToken token;

    @Column(nullable = false, length = 30)
    private String action;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TokenStatus statusAfter;

    @Column(nullable = false, length = 255)
    private String notes;

    @Column(nullable = false, updatable = false)
    private LocalDateTime eventTime;

    public TokenHistory() {
    }

    public TokenHistory(QueueToken token, String action, TokenStatus statusAfter, String notes) {
        this.token = token;
        this.action = action;
        this.statusAfter = statusAfter;
        this.notes = notes;
    }

    @PrePersist
    protected void onCreate() {
        this.eventTime = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public QueueToken getToken() {
        return token;
    }

    public void setToken(QueueToken token) {
        this.token = token;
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
}

