package com.resolve360.config;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.server.ResponseStatusException;

import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, Object>> handleResponseStatusException(
            ResponseStatusException ex,
            HttpServletRequest request
    ) {
        HttpStatus status = HttpStatus.resolve(ex.getStatusCode().value());
        if (status == null) {
            status = HttpStatus.INTERNAL_SERVER_ERROR;
        }
        String message = ex.getReason() != null ? ex.getReason() : status.getReasonPhrase();
        if (status.is5xxServerError()) {
            log.warn("Server error status {} at {}: {}", status.value(), request.getRequestURI(), message);
        }
        return buildBody(status, message, request);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, Object>> handleDataIntegrity(
            DataIntegrityViolationException ex,
            HttpServletRequest request
    ) {
        return buildBody(
                HttpStatus.CONFLICT,
                "Operation conflicts with existing data or missing required fields.",
                request
        );
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> handleIllegalArgument(
            IllegalArgumentException ex,
            HttpServletRequest request
    ) {
        return buildBody(HttpStatus.BAD_REQUEST, sanitizeMessage(ex.getMessage(), "Invalid request parameter"), request);
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<Map<String, Object>> handleUnreadableBody(
            Exception ex,
            HttpServletRequest request
    ) {
        return buildBody(HttpStatus.BAD_REQUEST, "Malformed JSON request payload or parameter", request);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Map<String, Object>> handleMaxUploadSize(
            MaxUploadSizeExceededException ex,
            HttpServletRequest request
    ) {
        return buildBody(HttpStatus.BAD_REQUEST, "Uploaded file exceeds maximum allowed size", request);
    }

    @ExceptionHandler({DataAccessException.class, SQLException.class})
    public ResponseEntity<Map<String, Object>> handleDatabaseException(
            Exception ex,
            HttpServletRequest request
    ) {
        log.error("Database exception at {}: {} - {}", request.getRequestURI(), ex.getClass().getSimpleName(), ex.getMessage());
        return buildBody(HttpStatus.INTERNAL_SERVER_ERROR, "A database processing error occurred", request);
    }

    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<Map<String, Object>> handleRuntimeException(
            RuntimeException ex,
            HttpServletRequest request
    ) {
        if (ex instanceof AccessDeniedException || ex instanceof AuthenticationException) {
            throw ex;
        }
        log.warn("Handled RuntimeException at {}: {} - {}", request.getRequestURI(), ex.getClass().getSimpleName(), ex.getMessage());
        String rawMessage = ex.getMessage() != null ? ex.getMessage() : "";
        String lower = rawMessage.toLowerCase(Locale.ROOT);
        HttpStatus status = lower.contains("not found")
                ? HttpStatus.NOT_FOUND
                : lower.contains("already exists") || lower.contains("already registered")
                        ? HttpStatus.CONFLICT
                        : HttpStatus.BAD_REQUEST;
        String safeMessage = sanitizeMessage(rawMessage, "Request processing failed");
        return buildBody(status, safeMessage, request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleGenericException(
            Exception ex,
            HttpServletRequest request
    ) {
        log.error("Unhandled exception at {}: {} - {}", request.getRequestURI(), ex.getClass().getSimpleName(), ex.getMessage());
        return buildBody(HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected internal error occurred", request);
    }

    private String sanitizeMessage(String rawMessage, String fallback) {
        if (rawMessage == null || rawMessage.isBlank()) {
            return fallback;
        }
        String lower = rawMessage.toLowerCase(Locale.ROOT);
        if (lower.contains("sql") || lower.contains("jdbc") || lower.contains("hibernate")
                || lower.contains("constraint") || lower.contains("postgres")
                || lower.contains("org.springframework") || lower.contains("com.resolve360")) {
            return fallback;
        }
        return rawMessage;
    }

    private ResponseEntity<Map<String, Object>> buildBody(
            HttpStatus status,
            String message,
            HttpServletRequest request
    ) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("timestamp", LocalDateTime.now());
        body.put("status", status.value());
        body.put("error", status.getReasonPhrase());
        body.put("message", message);
        body.put("path", request != null ? request.getRequestURI() : "");
        return ResponseEntity.status(status).body(body);
    }
}
