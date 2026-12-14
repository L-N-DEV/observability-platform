package com.enterprise.observability.observability;

import static org.junit.jupiter.api.Assertions.*;

import com.enterprise.observability.observability.metrics.BusinessMetrics;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

class BusinessMetricsTest {
  @Test
  void recordsBusinessCounters() {
    var registry = new SimpleMeterRegistry();
    var metrics = new BusinessMetrics(registry);
    metrics.orderCreated(23.5);
    metrics.orderProcessed();
    metrics.paymentFailed();
    assertEquals(1.0, registry.get("orders.created").tag("outcome", "success").counter().count());
    assertEquals(1.0, registry.get("orders.processed").tag("outcome", "success").counter().count());
    assertEquals(
        1.0, registry.get("payments.failures").tag("reason", "simulated").counter().count());
    assertEquals(1.0, registry.get("orders.amount").summary().count());
  }
}
