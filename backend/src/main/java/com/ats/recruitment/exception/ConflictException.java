package com.ats.recruitment.exception;

/**
 * Thrown when an operation conflicts with existing state, such as a duplicate email.
 */
public class ConflictException extends RuntimeException {
    public ConflictException(String message) {
        super(message);
    }
}
