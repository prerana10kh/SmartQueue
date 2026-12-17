package com.smartqueue.exception;

/**
 * Thrown when a customer tries to generate a new token while already having an active token.
 */
public class DuplicateTokenException extends RuntimeException {

    private final String existingTokenNumber;

    public DuplicateTokenException(String message, String existingTokenNumber) {
        super(message);
        this.existingTokenNumber = existingTokenNumber;
    }

    public String getExistingTokenNumber() {
        return existingTokenNumber;
    }
}

