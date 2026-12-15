package com.titangym.ecommerce.exception;

/** Mapped to 409 with {"error": message}: the request clashes with current state (e.g. stock). Message is user-safe. */
public class ConflictException extends RuntimeException {
    public ConflictException(String message) {
        super(message);
    }
}
