package com._5.scaffolding.exception;

/**
 * Thrown when login credentials are invalid. Mapped to HTTP 401.
 */
public class InvalidCredentialsException extends RuntimeException {
    public InvalidCredentialsException(String message) {
        super(message);
    }
}
