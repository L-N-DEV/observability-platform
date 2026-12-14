package com.enterprise.observability.actuator.health;

import jakarta.annotation.PreDestroy;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.admin.AdminClient;
import org.springframework.boot.actuate.health.*;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.stereotype.Component;

@Component("kafka")
public class KafkaHealthIndicator implements HealthIndicator {
  private final AdminClient client;

  public KafkaHealthIndicator(KafkaAdmin admin) {
    client = AdminClient.create(admin.getConfigurationProperties());
  }

  @Override
  public Health health() {
    try {
      client.describeCluster().clusterId().get(2, TimeUnit.SECONDS);
      return Health.up().withDetail("service", "kafka").build();
    } catch (Exception e) {
      return Health.down()
          .withDetail("service", "kafka")
          .withDetail("reason", "broker unavailable or timed out")
          .build();
    }
  }

  @PreDestroy
  void close() {
    client.close(java.time.Duration.ofSeconds(1));
  }
}
