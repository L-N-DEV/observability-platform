package com.enterprise.observability.actuator;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.enterprise.observability.actuator.health.DatabaseHealthIndicator;
import org.junit.jupiter.api.Test;
import org.springframework.boot.actuate.health.Status;
import org.springframework.jdbc.core.JdbcTemplate;

class HealthIndicatorTest {
  @Test
  void databaseUp() {
    JdbcTemplate jdbc = mock(JdbcTemplate.class);
    when(jdbc.queryForObject("select 1", Integer.class)).thenReturn(1);
    assertEquals(Status.UP, new DatabaseHealthIndicator(jdbc).health().getStatus());
  }

  @Test
  void failureDetailsDoNotExposeException() {
    JdbcTemplate jdbc = mock(JdbcTemplate.class);
    when(jdbc.queryForObject("select 1", Integer.class))
        .thenThrow(new RuntimeException("password leak"));
    var health = new DatabaseHealthIndicator(jdbc).health();
    assertEquals(Status.DOWN, health.getStatus());
    assertFalse(health.getDetails().toString().contains("password"));
  }
}
