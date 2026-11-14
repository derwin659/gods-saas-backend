package com.gods.saas.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.LocalDateTime;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ResponseStatus(HttpStatus.NOT_FOUND)
    public static class ResourceNotFoundException extends RuntimeException {
        public ResourceNotFoundException(String message) {
            super(message);
        }
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<?> handleResourceNotFound(ResourceNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of(
                "code", "NOT_FOUND",
                "message", ex.getMessage(),
                "timestamp", LocalDateTime.now()
        ));
    }
    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<?> handleBusiness(BusinessException ex) {
        HttpStatus status = switch (ex.getCode()) {
            case "SUBSCRIPTION_EXPIRED", "SUBSCRIPTION_INACTIVE" -> HttpStatus.FORBIDDEN;
            case "PLAN_LIMIT_BRANCHES", "PLAN_LIMIT_BARBERS", "PLAN_LIMIT_ADMINS" -> HttpStatus.CONFLICT;
            case "SUBSCRIPTION_NOT_FOUND", "PAYMENT_NOT_FOUND" -> HttpStatus.NOT_FOUND;
            case "PLAN_INVALID", "INVALID_AMOUNT", "PAYMENT_ALREADY_PENDING", "PAYMENT_ALREADY_REVIEWED" -> HttpStatus.BAD_REQUEST;
            default -> HttpStatus.CONFLICT;
        };

        return ResponseEntity.status(status).body(Map.of(
                "code", ex.getCode(),
                "message", ex.getMessage(),
                "timestamp", LocalDateTime.now()
        ));
    }

    @ExceptionHandler(ShowcaseUploadRateLimitException.class)
    public ResponseEntity<?> handleShowcaseUploadRateLimit(ShowcaseUploadRateLimitException ex) {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header("Retry-After", String.valueOf(ex.getRetryAfterSeconds()))
                .body(Map.of(
                        "code", "SHOWCASE_UPLOAD_RATE_LIMIT",
                        "message", ex.getMessage(),
                        "retryAfterSeconds", ex.getRetryAfterSeconds(),
                        "timestamp", LocalDateTime.now()
                ));
    }
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<?> handleMaxUploadSize(MaxUploadSizeExceededException ex) {
        return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE).body(Map.of(
                "code", "FILE_TOO_LARGE",
                "message", "El archivo es demasiado pesado. Academy admite videos de hasta 150 MB; la vitrina admite videos de hasta 35 MB y las fotos hasta 5 MB.",
                "timestamp", LocalDateTime.now()
        ));
    }
    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<?> handleRuntime(RuntimeException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of(
                "code", "BAD_REQUEST",
                "message", ex.getMessage(),
                "timestamp", LocalDateTime.now()
        ));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<?> handleGeneric(Exception ex) {
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of(
                "code", "INTERNAL_ERROR",
                "message", ex.getMessage() == null ? "Ocurrió un error interno" : ex.getMessage(),
                "timestamp", LocalDateTime.now()
        ));
    }
}