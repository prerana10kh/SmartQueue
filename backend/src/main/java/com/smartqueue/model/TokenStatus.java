package com.smartqueue.model;

/**
 * Represents the lifecycle states of a virtual queue token.
 */
public enum TokenStatus {
    WAITING,
    SERVING,
    COMPLETED,
    SKIPPED
}

