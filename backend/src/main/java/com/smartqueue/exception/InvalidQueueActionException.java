package com.smartqueue.exception;

/**
 * Thrown when an invalid queue transition or action is attempted (e.g. rejoining a completed token).
 */
public class InvalidQueueActionException extends RuntimeException {
    public InvalidQueueActionException(String message) {
        super(message);
    }
}

