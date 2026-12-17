package com.ats.recruitment.exception;

public class MailDeliveryException extends RuntimeException {
    public MailDeliveryException(String message) {
        super(message);
    }
}
