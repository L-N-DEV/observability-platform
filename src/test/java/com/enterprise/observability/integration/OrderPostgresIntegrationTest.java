package com.enterprise.observability.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Full-stack test: HTTP, bearer-token security (real authorities converter, method security and
 * audit events), service, JPA and the Flyway schema against real PostgreSQL. Only the token
 * signature check is stubbed, as there is no identity provider in this test.
 */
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
  @Autowired MeterRegistry meters;
  @MockitoBean JwtDecoder jwtDecoder;

  @BeforeEach
  void tokens() {
    when(jwtDecoder.decode(anyString()))
        .thenAnswer(
            call ->
                switch (call.<String>getArgument(0)) {
                  case "writer-token" -> jwt("orders:read orders:write");
                  case "reader-token" -> jwt("orders:read");
                  default -> throw new BadJwtException("invalid signature");
                });
  }

  @Test
  void orderLifecycleAgainstPostgres() throws Exception {
    var created =
        mvc.perform(
                bearer(post("/api/v1/orders"), "writer-token")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"customerReference\":\"it-customer\",\"amount\":18.25}"))
            .andExpect(status().isCreated())
            .andReturn();
    String id = json.readTree(created.getResponse().getContentAsString()).get("id").asText();
    assertThat(created.getResponse().getHeader("Location")).endsWith("/api/v1/orders/" + id);

    mvc.perform(bearer(post("/api/v1/orders/" + id + "/process"), "writer-token"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("PROCESSED"));

    mvc.perform(bearer(post("/api/v1/orders/" + id + "/payment-failure"), "writer-token"))
        .andExpect(status().isConflict());

    mvc.perform(bearer(get("/api/v1/orders?size=5"), "reader-token"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content[0].id").value(id));
  }

  @Test
  void readerTokenCannotCreateAndDenialIsAudited() throws Exception {
    double before = count("security.authorization.denied");
    mvc.perform(
            bearer(post("/api/v1/orders"), "reader-token")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"customerReference\":\"it-customer\",\"amount\":1.00}"))
        .andExpect(status().isForbidden());
    assertThat(count("security.authorization.denied")).isGreaterThan(before);
  }

  @Test
  void forgedTokenIsRejectedAndAuditedExactlyOnce() throws Exception {
    double before = failures();
    mvc.perform(bearer(get("/api/v1/orders"), "forged-token")).andExpect(status().isUnauthorized());
    assertThat(failures() - before).isEqualTo(1.0);
    assertThat(
            meters
                .find("security.authentication.failures")
                .tag("reason", "InvalidBearerTokenException")
                .counter())
        .isNotNull();
  }

  private double failures() {
    return meters.find("security.authentication.failures").counters().stream()
        .mapToDouble(c -> c.count())
        .sum();
  }

  private double count(String name) {
    var counter = meters.find(name).counter();
    return counter == null ? 0 : counter.count();
  }

  private static MockHttpServletRequestBuilder bearer(
      MockHttpServletRequestBuilder request, String token) {
    return request.header("Authorization", "Bearer " + token);
  }

  private static Jwt jwt(String scope) {
    return Jwt.withTokenValue("token")
        .header("alg", "RS256")
        .subject("integration-client")
        .claim("scope", scope)
        .issuedAt(Instant.now())
        .expiresAt(Instant.now().plusSeconds(300))
        .build();
  }
}
