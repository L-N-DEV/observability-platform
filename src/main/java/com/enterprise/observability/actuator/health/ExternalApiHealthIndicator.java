package com.enterprise.observability.actuator.health;

import java.time.Duration;
import java.util.Objects;
import org.springframework.boot.actuate.health.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component("externalApi")
public class ExternalApiHealthIndicator implements HealthIndicator {
  private final RestClient client;

  public ExternalApiHealthIndicator(
      RestClient.Builder builder, org.springframework.core.env.Environment env) {
    var factory = new SimpleClientHttpRequestFactory();
    Duration timeout = Objects.requireNonNull(Duration.ofSeconds(1));
    factory.setConnectTimeout(timeout);
    factory.setReadTimeout(timeout);
    client =
        builder
            .requestFactory(factory)
            .baseUrl(env.getRequiredProperty("app.external-api.health-url"))
            .build();
  }

  @Override
  public Health health() {
    try {
      client.get().retrieve().toBodilessEntity();
      return Health.up().withDetail("service", "external-api").build();
    } catch (Exception _) {
      return Health.down()
          .withDetail("service", "external-api")
          .withDetail("reason", "unavailable or timed out")
          .build();
    }
  }
}
