package com.enterprise.observability.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.enterprise.observability.dto.*;
import com.enterprise.observability.entity.OrderEntity;
import com.enterprise.observability.entity.OrderStatus;
import com.enterprise.observability.exception.InvalidOrderStateException;
import com.enterprise.observability.exception.ResourceNotFoundException;
import com.enterprise.observability.mapper.OrderMapper;
import com.enterprise.observability.observability.metrics.BusinessMetrics;
import com.enterprise.observability.repository.OrderRepository;
import com.enterprise.observability.service.impl.OrderServiceImpl;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.*;
import org.mapstruct.factory.Mappers;
import org.mockito.*;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

class OrderServiceTest {
  @Mock OrderRepository repository;
  SimpleMeterRegistry registry;
  OrderServiceImpl service;

  @BeforeEach
  void setup() {
    MockitoAnnotations.openMocks(this);
    registry = new SimpleMeterRegistry();
    service =
        new OrderServiceImpl(
            repository, Mappers.getMapper(OrderMapper.class), new BusinessMetrics(registry));
  }

  @Test
  void notFound() {
    when(repository.findById(any())).thenReturn(Optional.empty());
    assertThrows(ResourceNotFoundException.class, () -> service.get(UUID.randomUUID()));
  }

  @Test
  @SuppressWarnings("null")
  void createsOrderAndRecordsMetric() {
    when(repository.save(any())).thenAnswer(i -> i.getArgument(0));
    var result = service.create(new CreateOrderRequest("customer-a", new BigDecimal("12.50")));
    assertEquals("customer-a", result.customerReference());
    assertEquals(OrderStatus.CREATED, result.status());
    assertEquals(1.0, registry.get("orders.created").counter().count());
  }

  @Test
  void processesCreatedOrder() {
    var order = new OrderEntity("c", BigDecimal.TEN);
    when(repository.findById(any())).thenReturn(Optional.of(order));
    assertEquals(OrderStatus.PROCESSED, service.process(UUID.randomUUID()).status());
    assertEquals(1.0, registry.get("orders.processed").counter().count());
  }

  @Test
  void rejectsProcessingTwiceWithoutCountingMetric() {
    var order = new OrderEntity("c", BigDecimal.TEN);
    order.markPaymentFailed();
    when(repository.findById(any())).thenReturn(Optional.of(order));
    assertThrows(InvalidOrderStateException.class, () -> service.process(UUID.randomUUID()));
    assertEquals(0.0, registry.get("orders.processed").counter().count());
  }

  @Test
  void recordsPaymentFailure() {
    when(repository.findById(any())).thenReturn(Optional.of(new OrderEntity("c", BigDecimal.TEN)));
    assertEquals(OrderStatus.PAYMENT_FAILED, service.failPayment(UUID.randomUUID()).status());
    assertEquals(1.0, registry.get("payments.failures").counter().count());
  }

  @Test
  @SuppressWarnings("null")
  void listsPage() {
    var pageable = PageRequest.of(1, 1);
    when(repository.findAll(pageable))
        .thenReturn(new PageImpl<>(List.of(new OrderEntity("c", BigDecimal.ONE)), pageable, 3));
    var page = service.list(pageable);
    assertEquals(1, page.content().size());
    assertEquals(1, page.page());
    assertEquals(3, page.totalElements());
    assertEquals(3, page.totalPages());
  }
}
