package com.enterprise.observability.entity;

import com.enterprise.observability.exception.InvalidOrderStateException;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "orders")
public class OrderEntity {
  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  @Column(nullable = false, length = 100)
  private String customerReference;

  @Column(nullable = false, precision = 12, scale = 2)
  private BigDecimal amount;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 32)
  private OrderStatus status;

  @Column(nullable = false, updatable = false)
  private Instant createdAt;

  @Version private long version;

  protected OrderEntity() {}

  public OrderEntity(String customerReference, BigDecimal amount) {
    this.customerReference = customerReference;
    this.amount = amount;
    this.status = OrderStatus.CREATED;
    this.createdAt = Instant.now();
  }

  public UUID getId() {
    return id;
  }

  public String getCustomerReference() {
    return customerReference;
  }

  public BigDecimal getAmount() {
    return amount;
  }

  public OrderStatus getStatus() {
    return status;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  /** Moves a newly created order to {@link OrderStatus#PROCESSED}. */
  public void markProcessed() {
    transitionFromCreated(OrderStatus.PROCESSED);
  }

  /** Moves a newly created order to {@link OrderStatus#PAYMENT_FAILED}. */
  public void markPaymentFailed() {
    transitionFromCreated(OrderStatus.PAYMENT_FAILED);
  }

  private void transitionFromCreated(OrderStatus target) {
    if (status != OrderStatus.CREATED) {
      throw new InvalidOrderStateException(
          "Order in status " + status + " cannot transition to " + target);
    }
    status = target;
  }
}
