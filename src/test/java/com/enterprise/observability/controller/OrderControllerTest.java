package com.enterprise.observability.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.enterprise.observability.dto.OrderResponse;
import com.enterprise.observability.dto.PageResponse;
import com.enterprise.observability.entity.OrderStatus;
import com.enterprise.observability.exception.InvalidOrderStateException;
import com.enterprise.observability.exception.ResourceNotFoundException;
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
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(OrderController.class)
@Import(SecurityConfiguration.class)
@TestPropertySource(
    properties = {
      "app.security.monitoring.username=monitor",
      "app.security.monitoring.password=test-monitor-password",
      "app.security.application.username=app",
      "app.security.application.password=test-app-password"
    })
class OrderControllerTest {
  private static final MediaType PROBLEM = MediaType.APPLICATION_PROBLEM_JSON;

  @Autowired MockMvc mvc;
  @MockitoBean OrderService service;

  @Test
  void requiresAuthentication() throws Exception {
    mvc.perform(get("/api/v1/orders")).andExpect(status().isUnauthorized());
  }

  @Test
  @WithMockUser(roles = "MONITORING")
  void rejectsWrongRole() throws Exception {
    mvc.perform(get("/api/v1/orders")).andExpect(status().isForbidden());
  }

  @Test
  @WithMockUser(roles = "APP")
  void deniesUnmappedPathsByDefault() throws Exception {
    mvc.perform(get("/internal/anything")).andExpect(status().isForbidden());
  }

  @Test
  @WithMockUser(roles = "APP")
  void listsOrdersAsPage() throws Exception {
    when(service.list(any())).thenReturn(new PageResponse<>(List.of(sample()), 0, 20, 1, 1));
    mvc.perform(get("/api/v1/orders"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content[0].customerReference").value("customer-a"))
        .andExpect(jsonPath("$.totalElements").value(1));
  }

  @Test
  @WithMockUser(roles = "APP")
  void rejectsOversizedPage() throws Exception {
    mvc.perform(get("/api/v1/orders").param("size", "1000"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors[0].field").value("size"));
  }

  @Test
  @WithMockUser(roles = "APP")
  void createsOrderWithLocation() throws Exception {
    var order = sample();
    when(service.create(any())).thenReturn(order);
    mvc.perform(
            post("/api/v1/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"customerReference\":\"customer-a\",\"amount\":12.50}"))
        .andExpect(status().isCreated())
        .andExpect(header().string("Location", "http://localhost/api/v1/orders/" + order.id()));
  }

  @Test
  @WithMockUser(roles = "APP")
  void validationErrorsAreProblemDetails() throws Exception {
    mvc.perform(
            post("/api/v1/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"customerReference\":\"\",\"amount\":-1}"))
        .andExpect(status().isBadRequest())
        .andExpect(header().string("Content-Type", PROBLEM.toString()))
        .andExpect(jsonPath("$.type").value("https://errors.observability.example/validation"))
        .andExpect(jsonPath("$.errors.length()").value(2));
  }

  @Test
  @WithMockUser(roles = "APP")
  void malformedJsonIsBadRequestNotServerError() throws Exception {
    mvc.perform(post("/api/v1/orders").contentType(MediaType.APPLICATION_JSON).content("{oops"))
        .andExpect(status().isBadRequest());
  }

  @Test
  @WithMockUser(roles = "APP")
  void invalidUuidIsBadRequest() throws Exception {
    mvc.perform(get("/api/v1/orders/not-a-uuid"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.detail").value("Invalid value for 'id'"));
  }

  @Test
  @WithMockUser(roles = "APP")
  void missingOrderIsNotFound() throws Exception {
    when(service.get(any())).thenThrow(new ResourceNotFoundException("Order not found"));
    mvc.perform(get("/api/v1/orders/" + UUID.randomUUID()))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.status").value(404));
  }

  @Test
  @WithMockUser(roles = "APP")
  void invalidTransitionIsConflict() throws Exception {
    when(service.process(any())).thenThrow(new InvalidOrderStateException("no"));
    mvc.perform(post("/api/v1/orders/" + UUID.randomUUID() + "/process"))
        .andExpect(status().isConflict());
  }

  @Test
  @WithMockUser(roles = "APP")
  void unexpectedErrorsDoNotLeakDetails() throws Exception {
    when(service.get(any())).thenThrow(new IllegalStateException("db password=secret"));
    mvc.perform(get("/api/v1/orders/" + UUID.randomUUID()))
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
