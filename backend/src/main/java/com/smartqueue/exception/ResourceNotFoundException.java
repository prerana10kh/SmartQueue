package com.smartqueue.exception;

/**
 * Thrown when a requested token or customer does not exist.
 */
public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(String message) {
        super(message);
    }
}

