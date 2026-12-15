package com.titangym.ecommerce.exception;

/** Mapped to 403 with {"error": message}; the message must be safe to show to the user. */
public class ForbiddenException extends RuntimeException {
    public ForbiddenException(String message) {
        super(message);
    }
}
