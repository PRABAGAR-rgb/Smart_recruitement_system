package com.ats.recruitment.exception;

/**
 * Thrown when a request violates a domain rule or validation check.
 */
public class BadRequestException extends RuntimeException {
    public BadRequestException(String message) {
        super(message);
    }
}
