package com.enterprise.observability.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** Full-stack test: HTTP + security + service + JPA + Flyway schema against real PostgreSQL. */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
@ActiveProfiles("test")
class OrderPostgresIntegrationTest {
  @Container
  static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

  @DynamicPropertySource
  static void database(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", postgres::getJdbcUrl);
    registry.add("spring.datasource.username", postgres::getUsername);
    registry.add("spring.datasource.password", postgres::getPassword);
    // Validate the real migration rather than letting Hibernate generate the schema.
    registry.add("spring.flyway.enabled", () -> "true");
    registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
  }

  @Autowired MockMvc mvc;
  @Autowired ObjectMapper json;

  @Test
  void orderLifecycleAgainstPostgres() throws Exception {
    var created =
        mvc.perform(
                post("/api/v1/orders")
                    .with(httpBasic("app", "test-app-password"))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"customerReference\":\"it-customer\",\"amount\":18.25}"))
            .andExpect(status().isCreated())
            .andReturn();
    String id = json.readTree(created.getResponse().getContentAsString()).get("id").asText();
    assertThat(created.getResponse().getHeader("Location")).endsWith("/api/v1/orders/" + id);

    mvc.perform(
            post("/api/v1/orders/" + id + "/process").with(httpBasic("app", "test-app-password")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("PROCESSED"));

    mvc.perform(
            post("/api/v1/orders/" + id + "/payment-failure")
                .with(httpBasic("app", "test-app-password")))
        .andExpect(status().isConflict());

    mvc.perform(get("/api/v1/orders?size=5").with(httpBasic("app", "test-app-password")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content[0].id").value(id));
  }
}
