package com._5.scaffolding.exception;


import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

import java.sql.Timestamp;
import java.time.ZonedDateTime;
import java.util.stream.Collectors;

/**
 * Global exception handler for all REST controllers.
 *
 * <p>Maps domain and security exceptions to their HTTP status. Rule: every validation is 4XX,
 * never 5XX; the 500 stays only as a safety net for the unforeseen.
 */
@ControllerAdvice
public class GlobalExceptionHandler {

    /** Format validation (@Valid) failed → 400. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorApi> handleValidation(MethodArgumentNotValidException exception) {
        String message = exception.getBindingResult().getFieldErrors().stream()
                .map(e -> e.getField() + ": " + e.getDefaultMessage())
                .collect(Collectors.joining(", "));
        return build(message, HttpStatus.BAD_REQUEST);
    }

    /** Business rule violated → 400. */
    @ExceptionHandler(BusinessRuleException.class)
    public ResponseEntity<ErrorApi> handleBusinessRule(BusinessRuleException exception) {
        return build(exception.getMessage(), HttpStatus.BAD_REQUEST);
    }

    /** Resource not found → 404. */
    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ErrorApi> handleNotFound(ResourceNotFoundException exception) {
        return build(exception.getMessage(), HttpStatus.NOT_FOUND);
    }

    /** Invalid login credentials → 401. */
    @ExceptionHandler(InvalidCredentialsException.class)
    public ResponseEntity<ErrorApi> handleInvalidCredentials(InvalidCredentialsException exception) {
        return build(exception.getMessage(), HttpStatus.UNAUTHORIZED);
    }

    /** Resource owned by another user (ownership) → 403. */
    @ExceptionHandler(ForbiddenAccessException.class)
    public ResponseEntity<ErrorApi> handleForbidden(ForbiddenAccessException exception) {
        return build(exception.getMessage(), HttpStatus.FORBIDDEN);
    }

    /**
     * Safety net: any unforeseen exception → 500.
     *
     * @param exception the caught exception
     * @return a structured error response with the exception message
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorApi> handleError(Exception exception) {
        return build(exception.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
    }

    private ResponseEntity<ErrorApi> build(String message, HttpStatus status) {
        ErrorApi error = ErrorApi.builder()
                .timestamp(String.valueOf(Timestamp.from(ZonedDateTime.now().toInstant())))
                .error(status.getReasonPhrase())
                .status(status.value())
                .message(message)
                .build();
        return ResponseEntity.status(status).body(error);
    }
}
