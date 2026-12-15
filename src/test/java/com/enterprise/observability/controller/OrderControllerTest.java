package com.enterprise.observability.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.enterprise.observability.dto.OrderResponse;
import com.enterprise.observability.dto.PageResponse;
import com.enterprise.observability.entity.OrderStatus;
import com.enterprise.observability.exception.InvalidOrderStateException;
import com.enterprise.observability.exception.ResourceNotFoundException;
import com.enterprise.observability.security.OrderScopes;
import com.enterprise.observability.security.SecurityConfiguration;
import com.enterprise.observability.service.OrderService;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@WebMvcTest(OrderController.class)
@Import(SecurityConfiguration.class)
@TestPropertySource(
    properties = {
      "app.security.monitoring.username=monitor",
      "app.security.monitoring.password=test-monitor-password",
      "app.security.cors.allowed-origins=https://app.example.com"
    })
class OrderControllerTest {
  private static final MediaType PROBLEM = MediaType.APPLICATION_PROBLEM_JSON;

  @Autowired MockMvc mvc;
  @MockitoBean OrderService service;
  @MockitoBean JwtDecoder jwtDecoder;

  private static RequestPostProcessor reader() {
    return jwt().authorities(new SimpleGrantedAuthority(OrderScopes.READ));
  }

  private static RequestPostProcessor writer() {
    return jwt()
        .authorities(
            new SimpleGrantedAuthority(OrderScopes.READ),
            new SimpleGrantedAuthority(OrderScopes.WRITE));
  }

  @Test
  void missingTokenIsUnauthorizedWithBearerChallenge() throws Exception {
    mvc.perform(get("/api/v1/orders"))
        .andExpect(status().isUnauthorized())
        .andExpect(header().string("WWW-Authenticate", "Bearer"))
        .andExpect(header().string("Content-Type", PROBLEM.toString()))
        .andExpect(jsonPath("$.type").value("https://errors.observability.example/unauthorized"));
  }

  @Test
  void invalidTokenIsUnauthorized() throws Exception {
    when(jwtDecoder.decode("forged")).thenThrow(new BadJwtException("bad signature"));
    mvc.perform(get("/api/v1/orders").header("Authorization", "Bearer forged"))
        .andExpect(status().isUnauthorized())
        .andExpect(
            header()
                .string(
                    "WWW-Authenticate",
                    org.hamcrest.Matchers.containsString("error=\"invalid_token\"")))
        .andExpect(jsonPath("$.detail").value("Missing, invalid or expired access token"));
  }

  @Test
  void readScopeCannotWrite() throws Exception {
    mvc.perform(
            post("/api/v1/orders")
                .with(reader())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"customerReference\":\"customer-a\",\"amount\":12.50}"))
        .andExpect(status().isForbidden())
        .andExpect(
            header()
                .string(
                    "WWW-Authenticate",
                    org.hamcrest.Matchers.containsString("error=\"insufficient_scope\"")))
        .andExpect(jsonPath("$.type").value("https://errors.observability.example/forbidden"));
  }

  @Test
  void tokenWithoutScopesCannotRead() throws Exception {
    mvc.perform(get("/api/v1/orders").with(jwt())).andExpect(status().isForbidden());
  }

  @Test
  void deniesUnmappedPathsByDefault() throws Exception {
    mvc.perform(get("/internal/anything").with(writer())).andExpect(status().isForbidden());
  }

  @Test
  void corsPreflightAllowsConfiguredOrigin() throws Exception {
    mvc.perform(
            options("/api/v1/orders")
                .header("Origin", "https://app.example.com")
                .header("Access-Control-Request-Method", "POST"))
        .andExpect(status().isOk())
        .andExpect(header().string("Access-Control-Allow-Origin", "https://app.example.com"));
  }

  @Test
  void corsPreflightRejectsUnknownOrigin() throws Exception {
    mvc.perform(
            options("/api/v1/orders")
                .header("Origin", "https://evil.example.com")
                .header("Access-Control-Request-Method", "POST"))
        .andExpect(status().isForbidden());
  }

  @Test
  void listsOrdersAsPage() throws Exception {
    when(service.list(any())).thenReturn(new PageResponse<>(List.of(sample()), 0, 20, 1, 1));
    mvc.perform(get("/api/v1/orders").with(reader()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content[0].customerReference").value("customer-a"))
        .andExpect(jsonPath("$.totalElements").value(1));
  }

  @Test
  void rejectsOversizedPage() throws Exception {
    mvc.perform(get("/api/v1/orders").with(reader()).param("size", "1000"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors[0].field").value("size"));
  }

  @Test
  void createsOrderWithLocation() throws Exception {
    var order = sample();
    when(service.create(any())).thenReturn(order);
    mvc.perform(
            post("/api/v1/orders")
                .with(writer())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"customerReference\":\"customer-a\",\"amount\":12.50}"))
        .andExpect(status().isCreated())
        .andExpect(header().string("Location", "http://localhost/api/v1/orders/" + order.id()));
  }

  @Test
  void validationErrorsAreProblemDetails() throws Exception {
    mvc.perform(
            post("/api/v1/orders")
                .with(writer())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"customerReference\":\"\",\"amount\":-1}"))
        .andExpect(status().isBadRequest())
        .andExpect(header().string("Content-Type", PROBLEM.toString()))
        .andExpect(jsonPath("$.type").value("https://errors.observability.example/validation"))
        .andExpect(jsonPath("$.errors.length()").value(2));
  }

  @Test
  void malformedJsonIsBadRequestNotServerError() throws Exception {
    mvc.perform(
            post("/api/v1/orders")
                .with(writer())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{oops"))
        .andExpect(status().isBadRequest());
  }

  @Test
  void invalidUuidIsBadRequest() throws Exception {
    mvc.perform(get("/api/v1/orders/not-a-uuid").with(reader()))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.detail").value("Invalid value for 'id'"));
  }

  @Test
  void missingOrderIsNotFound() throws Exception {
    when(service.get(any())).thenThrow(new ResourceNotFoundException("Order not found"));
    mvc.perform(get("/api/v1/orders/" + UUID.randomUUID()).with(reader()))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.status").value(404));
  }

  @Test
  void invalidTransitionIsConflict() throws Exception {
    when(service.process(any())).thenThrow(new InvalidOrderStateException("no"));
    mvc.perform(post("/api/v1/orders/" + UUID.randomUUID() + "/process").with(writer()))
        .andExpect(status().isConflict());
  }

  @Test
  void unexpectedErrorsDoNotLeakDetails() throws Exception {
    when(service.get(any())).thenThrow(new IllegalStateException("db password=secret"));
    mvc.perform(get("/api/v1/orders/" + UUID.randomUUID()).with(reader()))
        .andExpect(status().isInternalServerError())
        .andExpect(jsonPath("$.detail").value("An unexpected error occurred"));
  }

  private static OrderResponse sample() {
    return new OrderResponse(
        UUID.randomUUID(),
        "customer-a",
        new BigDecimal("12.50"),
        OrderStatus.CREATED,
        Instant.parse("2026-01-01T00:00:00Z"));
  }
}
