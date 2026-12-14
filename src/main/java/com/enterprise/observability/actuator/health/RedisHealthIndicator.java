package com.enterprise.observability.actuator.health;

import org.springframework.boot.actuate.health.*;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.stereotype.Component;

@Component("redis")
public class RedisHealthIndicator implements HealthIndicator {
  private final RedisConnectionFactory factory;

  public RedisHealthIndicator(RedisConnectionFactory f) {
    factory = f;
  }

  @Override
  public Health health() {
    try (var connection = factory.getConnection()) {
      String pong = connection.ping();
      return "PONG".equalsIgnoreCase(pong)
          ? Health.up().withDetail("service", "redis").build()
          : Health.down()
              .withDetail("service", "redis")
              .withDetail("reason", "unexpected response")
              .build();
    } catch (Exception e) {
      return Health.down()
          .withDetail("service", "redis")
          .withDetail("reason", "unavailable")
          .build();
    }
  }
}
