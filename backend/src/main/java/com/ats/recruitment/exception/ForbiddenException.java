package com.ats.recruitment.exception;

/**
 * Thrown when a caller attempts an action not permitted for their role or security boundary.
 */
public class ForbiddenException extends RuntimeException {
    public ForbiddenException(String message) {
        super(message);
    }
}
