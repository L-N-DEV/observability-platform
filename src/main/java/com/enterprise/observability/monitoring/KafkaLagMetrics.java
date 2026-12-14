package com.enterprise.observability.monitoring;

import io.micrometer.core.instrument.MeterRegistry;
import jakarta.annotation.PreDestroy;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.admin.OffsetSpec;
import org.apache.kafka.common.TopicPartition;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Periodically samples committed offsets; never performs Kafka calls on request threads. */
@Component
public class KafkaLagMetrics {
  private final AdminClient client;
  private final String group;
  private final AtomicLong lag = new AtomicLong(-1);
  private final AtomicLong available = new AtomicLong(0);

  public KafkaLagMetrics(
      KafkaAdmin kafkaAdmin,
      MeterRegistry registry,
      @Value("${app.kafka-lag.consumer-group:observability-platform}") String group) {
    this.client = AdminClient.create(kafkaAdmin.getConfigurationProperties());
    this.group = group;
    registry.gauge(
        "kafka.consumer.lag", io.micrometer.core.instrument.Tags.of("group", group), lag);
    registry.gauge(
        "kafka.consumer.lag.available",
        io.micrometer.core.instrument.Tags.of("group", group),
        available);
  }

  @Scheduled(
      fixedDelayString = "${app.kafka-lag.interval:30s}",
      initialDelayString = "${app.kafka-lag.initial-delay:10s}")
  public void refresh() {
    try {
      var committed =
          client
              .listConsumerGroupOffsets(group)
              .partitionsToOffsetAndMetadata()
              .get(2, TimeUnit.SECONDS);
      if (committed.isEmpty()) {
        lag.set(0);
        available.set(1);
        return;
      }
      Map<TopicPartition, OffsetSpec> requests = new HashMap<>();
      committed.keySet().forEach(partition -> requests.put(partition, OffsetSpec.latest()));
      var latest = client.listOffsets(requests).all().get(2, TimeUnit.SECONDS);
      long total =
          committed.entrySet().stream()
              .mapToLong(
                  entry ->
                      Math.max(0, latest.get(entry.getKey()).offset() - entry.getValue().offset()))
              .sum();
      lag.set(total);
      available.set(1);
    } catch (Exception ignored) {
      // Keep the last successful sample; availability lets dashboards distinguish stale/unknown
      // data.
      available.set(0);
    }
  }

  @PreDestroy
  void close() {
    client.close(java.time.Duration.ofSeconds(1));
  }
}
