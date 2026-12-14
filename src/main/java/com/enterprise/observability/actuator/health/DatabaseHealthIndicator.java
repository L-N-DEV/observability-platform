package com.enterprise.observability.actuator.health;

import org.springframework.boot.actuate.health.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component("databaseConnectivity")
public class DatabaseHealthIndicator implements HealthIndicator {
  private final JdbcTemplate jdbc;

  public DatabaseHealthIndicator(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public Health health() {
    try {
      jdbc.queryForObject("select 1", Integer.class);
      return Health.up().withDetail("service", "postgresql").build();
    } catch (Exception e) {
      return Health.down()
          .withDetail("service", "postgresql")
          .withDetail("reason", "query failed")
          .build();
    }
  }
}
