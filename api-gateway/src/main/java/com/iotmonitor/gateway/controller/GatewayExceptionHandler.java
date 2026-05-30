package com.iotmonitor.gateway.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.ResourceAccessException;

/** Translates gateway-level failures into gateway-appropriate HTTP statuses. */
@RestControllerAdvice
public class GatewayExceptionHandler {

    /** Unknown path prefix -> 404 instead of a generic 500. */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<String> handleNoRoute(IllegalArgumentException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ex.getMessage());
    }

    /** Downstream connect/read failure or timeout -> 502 instead of 500. */
    @ExceptionHandler(ResourceAccessException.class)
    public ResponseEntity<String> handleDownstreamUnavailable(ResourceAccessException ex) {
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body("Downstream service unavailable");
    }
}