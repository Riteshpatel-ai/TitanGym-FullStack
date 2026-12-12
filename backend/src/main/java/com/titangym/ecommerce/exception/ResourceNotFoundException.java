package com.titangym.ecommerce.exception;

/**
 * A requested resource does not exist (mapped to 404 by {@link GlobalExceptionHandler}).
 */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
