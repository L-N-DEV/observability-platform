package com.enterprise.observability.actuator.health;

import java.time.Duration;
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
    factory.setConnectTimeout(Duration.ofSeconds(1));
    factory.setReadTimeout(Duration.ofSeconds(1));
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
    } catch (Exception e) {
      return Health.down()
          .withDetail("service", "external-api")
          .withDetail("reason", "unavailable or timed out")
          .build();
    }
  }
}
