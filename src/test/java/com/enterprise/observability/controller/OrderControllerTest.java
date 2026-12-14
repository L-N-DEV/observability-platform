package com.enterprise.observability.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.enterprise.observability.security.SecurityConfiguration;
import com.enterprise.observability.service.OrderService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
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
  @Autowired MockMvc mvc;
  @MockitoBean OrderService service;

  @Test
  void requiresAuthentication() throws Exception {
    mvc.perform(get("/api/v1/orders")).andExpect(status().isUnauthorized());
  }

  @Test
  @WithMockUser(roles = "APP")
  void permitsApplicationRole() throws Exception {
    mvc.perform(get("/api/v1/orders")).andExpect(status().isOk());
  }
}
