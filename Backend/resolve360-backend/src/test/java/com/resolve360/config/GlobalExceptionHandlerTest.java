package com.resolve360.config;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();
    private final MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/test");

    @Test
    void mapsNotFoundAndBusinessErrorsWithoutReturning500() {
        ResponseEntity<Map<String, Object>> notFound =
                handler.handleRuntimeException(new RuntimeException("Request not found"), request);
        assertEquals(HttpStatus.NOT_FOUND, notFound.getStatusCode());
        assertEquals("Request not found", notFound.getBody().get("message"));

        ResponseEntity<Map<String, Object>> badRequest =
                handler.handleRuntimeException(new RuntimeException("Staff is not available"), request);
        assertEquals(HttpStatus.BAD_REQUEST, badRequest.getStatusCode());
        assertEquals("Staff is not available", badRequest.getBody().get("message"));

        ResponseEntity<Map<String, Object>> conflict =
                handler.handleDataIntegrity(new DataIntegrityViolationException("dup"), request);
        assertEquals(HttpStatus.CONFLICT, conflict.getStatusCode());

        ResponseEntity<Map<String, Object>> statusEx =
                handler.handleResponseStatusException(
                        new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "AI offline"),
                        request
                );
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, statusEx.getStatusCode());
        assertEquals("AI offline", statusEx.getBody().get("message"));

        assertThrows(AccessDeniedException.class,
                () -> handler.handleRuntimeException(new AccessDeniedException("Forbidden"), request));
    }
}
