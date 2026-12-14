package com.enterprise.observability.exception;

import java.time.Instant;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;

@RestControllerAdvice
public class ApiExceptionHandler {
  private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

  @ExceptionHandler(ResourceNotFoundException.class)
  ResponseEntity<?> missing(RuntimeException e) {
    return ResponseEntity.status(404)
        .body(
            Map.of(
                "timestamp",
                Instant.now(),
                "status",
                404,
                "error",
                "Not Found",
                "message",
                e.getMessage()));
  }

  @ExceptionHandler(IllegalStateException.class)
  ResponseEntity<?> conflict(RuntimeException e) {
    return ResponseEntity.status(409)
        .body(
            Map.of(
                "timestamp",
                Instant.now(),
                "status",
                409,
                "error",
                "Conflict",
                "message",
                e.getMessage()));
  }

  @ExceptionHandler(MethodArgumentNotValidException.class)
  ResponseEntity<?> invalid(MethodArgumentNotValidException e) {
    return ResponseEntity.badRequest()
        .body(
            Map.of(
                "timestamp",
                Instant.now(),
                "status",
                400,
                "error",
                "Bad Request",
                "message",
                "Request validation failed"));
  }

  @ExceptionHandler(Exception.class)
  ResponseEntity<?> internal(Exception e) {
    log.error("Unhandled API failure: {}", e.getClass().getSimpleName());
    return ResponseEntity.internalServerError()
        .body(
            Map.of(
                "timestamp",
                Instant.now(),
                "status",
                500,
                "error",
                "Internal Server Error",
                "message",
                "An unexpected error occurred"));
  }
}
