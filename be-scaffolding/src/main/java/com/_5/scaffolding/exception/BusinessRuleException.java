package com._5.scaffolding.exception;

/**
 * Thrown when a domain/business rule is violated. Mapped to HTTP 400.
 */
public class BusinessRuleException extends RuntimeException {
    public BusinessRuleException(String message) {
        super(message);
    }
}
