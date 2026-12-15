package com.enterprise.observability.exception;

import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import jakarta.validation.ConstraintViolationException;
import java.net.URI;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.*;
import org.springframework.lang.Nullable;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Translates failures into RFC 9457 {@code application/problem+json} responses. Framework errors
 * (malformed JSON, unsupported media type, unknown route, ...) keep their correct 4xx status via
 * {@link ResponseEntityExceptionHandler}; every response carries the trace id for correlation.
 */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {
  private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);
  public static final String TYPE_BASE = "https://errors.observability.example/";

  private final ObjectProvider<Tracer> tracer;

  public ApiExceptionHandler(ObjectProvider<Tracer> tracer) {
    this.tracer = tracer;
  }

  @ExceptionHandler(ResourceNotFoundException.class)
  ProblemDetail notFound(ResourceNotFoundException e) {
    return problem(HttpStatus.NOT_FOUND, "not-found", e.getMessage());
  }

  @ExceptionHandler(InvalidOrderStateException.class)
  ProblemDetail invalidState(InvalidOrderStateException e) {
    return problem(HttpStatus.CONFLICT, "invalid-state", e.getMessage());
  }

  @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
  ProblemDetail concurrentModification(ObjectOptimisticLockingFailureException e) {
    return problem(
        HttpStatus.CONFLICT,
        "concurrent-modification",
        "The resource was modified concurrently; retry the request");
  }

  @ExceptionHandler(MethodArgumentTypeMismatchException.class)
  ProblemDetail typeMismatch(MethodArgumentTypeMismatchException e) {
    return problem(
        HttpStatus.BAD_REQUEST, "invalid-parameter", "Invalid value for '" + e.getName() + "'");
  }

  @ExceptionHandler(ConstraintViolationException.class)
  ProblemDetail constraintViolation(ConstraintViolationException e) {
    var detail = problem(HttpStatus.BAD_REQUEST, "validation", "Request validation failed");
    detail.setProperty(
        "errors",
        e.getConstraintViolations().stream()
            .map(v -> fieldError(lastNode(v.getPropertyPath().toString()), v.getMessage()))
            .toList());
    return detail;
  }

  /**
   * Security exceptions raised inside controllers (e.g. {@code @PreAuthorize}) must reach Spring
   * Security's ExceptionTranslationFilter, which renders the proper 401/403 with the OAuth2
   * challenge header, instead of falling into the catch-all 500 handler below.
   */
  @ExceptionHandler({AccessDeniedException.class, AuthenticationException.class})
  void rethrowSecurityException(RuntimeException e) {
    throw e;
  }

  @ExceptionHandler(Exception.class)
  ProblemDetail unexpected(Exception e) {
    log.error("Unhandled API failure", e);
    return problem(HttpStatus.INTERNAL_SERVER_ERROR, "internal", "An unexpected error occurred");
  }

  @Override
  protected ResponseEntity<Object> handleMethodArgumentNotValid(
      MethodArgumentNotValidException e,
      HttpHeaders headers,
      HttpStatusCode status,
      WebRequest request) {
    var detail = problem(HttpStatus.BAD_REQUEST, "validation", "Request validation failed");
    detail.setProperty(
        "errors",
        e.getBindingResult().getFieldErrors().stream()
            .map(f -> fieldError(f.getField(), f.getDefaultMessage()))
            .toList());
    return ResponseEntity.badRequest().body(detail);
  }

  @Override
  protected ResponseEntity<Object> handleHandlerMethodValidationException(
      HandlerMethodValidationException e,
      HttpHeaders headers,
      HttpStatusCode status,
      WebRequest request) {
    var detail = problem(HttpStatus.BAD_REQUEST, "validation", "Request validation failed");
    detail.setProperty(
        "errors",
        e.getParameterValidationResults().stream()
            .flatMap(
                r ->
                    r.getResolvableErrors().stream()
                        .map(
                            err ->
                                fieldError(
                                    r.getMethodParameter().getParameterName(),
                                    err.getDefaultMessage())))
            .toList());
    return ResponseEntity.badRequest().body(detail);
  }

  /** Enriches framework-generated problems (400/404/405/415, ...) with the trace id. */
  @Override
  protected ResponseEntity<Object> createResponseEntity(
      @Nullable Object body, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
    if (body instanceof ProblemDetail detail) {
      addTraceId(detail);
    }
    return super.createResponseEntity(body, headers, status, request);
  }

  private ProblemDetail problem(HttpStatus status, String type, String detailMessage) {
    var detail = ProblemDetail.forStatusAndDetail(status, detailMessage);
    detail.setType(URI.create(TYPE_BASE + type));
    addTraceId(detail);
    return detail;
  }

  private void addTraceId(ProblemDetail detail) {
    Tracer current = tracer.getIfAvailable();
    Span span = current == null ? null : current.currentSpan();
    if (span != null) {
      detail.setProperty("traceId", span.context().traceId());
    }
  }

  private static Map<String, String> fieldError(@Nullable String field, @Nullable String message) {
    return Map.of(
        "field", field == null ? "" : field, "message", message == null ? "invalid" : message);
  }

  private static String lastNode(String path) {
    List<String> parts = List.of(path.split("\\."));
    return parts.getLast();
  }
}
