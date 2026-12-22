package com.fooddonation.backend.exception;

public class EmailDeliveryException extends RuntimeException {

    public EmailDeliveryException() {
        super("Email could not be delivered via SMTP");
    }

    public EmailDeliveryException(String message) {
        super(message);
    }

    public EmailDeliveryException(String message, Throwable cause) {
        super(message, cause);
    }
}
