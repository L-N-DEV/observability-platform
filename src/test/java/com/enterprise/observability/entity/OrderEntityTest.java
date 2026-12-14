package com.enterprise.observability.entity;

import static org.junit.jupiter.api.Assertions.*;

import com.enterprise.observability.exception.InvalidOrderStateException;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class OrderEntityTest {
  @Test
  void newOrderStartsCreated() {
    assertEquals(OrderStatus.CREATED, new OrderEntity("c", BigDecimal.ONE).getStatus());
  }

  @Test
  void terminalStatesCannotTransition() {
    var processed = new OrderEntity("c", BigDecimal.ONE);
    processed.markProcessed();
    assertThrows(InvalidOrderStateException.class, processed::markPaymentFailed);
    assertThrows(InvalidOrderStateException.class, processed::markProcessed);
    assertEquals(OrderStatus.PROCESSED, processed.getStatus());
  }
}
