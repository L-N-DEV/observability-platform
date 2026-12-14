package com.enterprise.observability.observability.metrics;

import io.micrometer.core.instrument.*;
import org.springframework.stereotype.Component;

@Component
public class BusinessMetrics {
  private final Counter created, processed, paymentFailures;
  private final DistributionSummary amounts;

  public BusinessMetrics(MeterRegistry r) {
    created = r.counter("orders.created", "outcome", "success");
    processed = r.counter("orders.processed", "outcome", "success");
    paymentFailures = r.counter("payments.failures", "reason", "simulated");
    amounts =
        DistributionSummary.builder("orders.amount")
            .description("Accepted order amount")
            .baseUnit("currency")
            .publishPercentileHistogram()
            .register(r);
  }

  public void orderCreated(double amount) {
    created.increment();
    amounts.record(amount);
  }

  public void orderProcessed() {
    processed.increment();
  }

  public void paymentFailed() {
    paymentFailures.increment();
  }
}
