package com.bank.mobileapp.exception;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(AccountNotFoundException.class)
    public ResponseEntity<Map<String, String>> handleNotFound(AccountNotFoundException e) {
        return build(HttpStatus.NOT_FOUND, e.getMessage());
    }

    @ExceptionHandler({UserAlreadyExistsException.class, IdempotencyConflictException.class})
    public ResponseEntity<Map<String, String>> handleConflict(RuntimeException e) {
        return build(HttpStatus.CONFLICT, e.getMessage());
    }

    @ExceptionHandler({InvalidInputException.class, InvalidAmountException.class,
            InvalidCodeException.class, InsufficientBalanceException.class,
            LimitExceededException.class})
    public ResponseEntity<Map<String, String>> handleBadRequest(RuntimeException e) {
        return build(HttpStatus.BAD_REQUEST, e.getMessage());
    }

    @ExceptionHandler(TooManyRequestsException.class)
    public ResponseEntity<Map<String, String>> handleTooMany(TooManyRequestsException e) {
        return build(HttpStatus.TOO_MANY_REQUESTS, e.getMessage());
    }

    @ExceptionHandler(AccountLockedException.class)
    public ResponseEntity<Map<String, String>> handleLocked(AccountLockedException e) {
        return build(HttpStatus.LOCKED, e.getMessage());
    }

    @ExceptionHandler(OtpDeliveryException.class)
    public ResponseEntity<Map<String, String>> handleDelivery(OtpDeliveryException e) {
        return build(HttpStatus.SERVICE_UNAVAILABLE, e.getMessage());
    }

    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<Map<String, String>> handleBadCredentials(BadCredentialsException e) {
        return build(HttpStatus.UNAUTHORIZED, "invalid username or password");
    }

    // lock timeout or a lost race: nothing was changed, the client can retry
    @ExceptionHandler(ConcurrencyFailureException.class)
    public ResponseEntity<Map<String, String>> handleConcurrency(ConcurrencyFailureException e) {
        log.warn("concurrency failure: {}", e.getMessage());
        return build(HttpStatus.CONFLICT, "the system is busy, please try again");
    }

    // the database refused a duplicate (for example two identical requests at once)
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, String>> handleIntegrity(DataIntegrityViolationException e) {
        log.warn("data integrity violation: {}", e.getMessage());
        return build(HttpStatus.CONFLICT, "duplicate request");
    }

    // standard Spring web errors (bad JSON, missing header, 404, 405...) keep their correct status
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body,
                                                             HttpHeaders headers,
                                                             HttpStatusCode statusCode,
                                                             WebRequest request) {
        String message = switch (statusCode.value()) {
            case 400 -> "invaild input";
            case 404 -> "not found";
            case 405 -> "method not allowed";
            case 415 -> "unsupported media type";
            default -> "something went wrong";
        };
        return ResponseEntity.status(statusCode).body(Map.of("message", message));
    }

    // last safety net: log the details, show the user nothing internal
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, String>> handleOther(Exception e) {
        log.error("unexpected error", e);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "something went wrong");
    }

    private ResponseEntity<Map<String, String>> build(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(Map.of("message", message));
    }
}