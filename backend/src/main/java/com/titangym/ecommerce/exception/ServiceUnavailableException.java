package com.titangym.ecommerce.exception;

/** Mapped to 503 with {"error": message}; the message must be safe to show to the caller. */
public class ServiceUnavailableException extends RuntimeException {
    public ServiceUnavailableException(String message) {
        super(message);
    }
}
