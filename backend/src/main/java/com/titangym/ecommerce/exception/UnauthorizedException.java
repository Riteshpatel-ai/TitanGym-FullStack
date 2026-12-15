package com.titangym.ecommerce.exception;

/** Mapped to 401 with {"error": message}; the message must be safe to show to the user. */
public class UnauthorizedException extends RuntimeException {
    public UnauthorizedException(String message) {
        super(message);
    }
}
