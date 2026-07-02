package com._5.scaffolding.exception;

/**
 * Thrown when an authenticated user tries to operate a resource they do not own
 * (ownership check). Mapped to HTTP 403.
 */
public class ForbiddenAccessException extends RuntimeException {
    public ForbiddenAccessException(String message) {
        super(message);
    }
}
