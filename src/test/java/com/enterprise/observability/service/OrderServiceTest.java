package com.enterprise.observability.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.enterprise.observability.dto.*;
import com.enterprise.observability.exception.ResourceNotFoundException;
import com.enterprise.observability.mapper.OrderMapper;
import com.enterprise.observability.observability.metrics.BusinessMetrics;
import com.enterprise.observability.repository.OrderRepository;
import com.enterprise.observability.service.impl.OrderServiceImpl;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.math.BigDecimal;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.*;
import org.mockito.*;

class OrderServiceTest {
  @Mock OrderRepository repository;
  OrderServiceImpl service;

  @BeforeEach
  void setup() {
    MockitoAnnotations.openMocks(this);
    service =
        new OrderServiceImpl(
            repository, new OrderMapper(), new BusinessMetrics(new SimpleMeterRegistry()));
  }

  @Test
  void notFound() {
    when(repository.findById(any())).thenReturn(Optional.empty());
    assertThrows(
        ResourceNotFoundException.class,
        () -> service.get(Objects.requireNonNull(UUID.randomUUID())));
  }

  @Test
  void createsOrder() {
    stubSave();
    var result = service.create(new CreateOrderRequest("customer-a", new BigDecimal("12.50")));
    assertEquals("customer-a", result.customerReference());
    verifySave();
  }

  @SuppressWarnings("null")
  private void stubSave() {
    when(repository.save(any())).thenAnswer(i -> i.getArgument(0));
  }

  @SuppressWarnings("null")
  private void verifySave() {
    verify(repository).save(any());
  }
}
