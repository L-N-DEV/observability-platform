package com.enterprise.observability.service.impl;

import com.enterprise.observability.dto.*;
import com.enterprise.observability.entity.*;
import com.enterprise.observability.exception.ResourceNotFoundException;
import com.enterprise.observability.mapper.OrderMapper;
import com.enterprise.observability.observability.metrics.BusinessMetrics;
import com.enterprise.observability.repository.OrderRepository;
import com.enterprise.observability.service.OrderService;
import io.micrometer.observation.annotation.Observed;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderServiceImpl implements OrderService {
  private final OrderRepository repository;
  private final OrderMapper mapper;
  private final BusinessMetrics metrics;

  public OrderServiceImpl(OrderRepository r, OrderMapper m, BusinessMetrics b) {
    repository = r;
    mapper = m;
    metrics = b;
  }

  @Override
  @Transactional
  @Observed(name = "order.create")
  public OrderResponse create(CreateOrderRequest r) {
    OrderEntity entity = Objects.requireNonNull(mapper.toEntity(r));
    OrderEntity e = repository.save(entity);
    metrics.orderCreated(r.amount().doubleValue());
    return mapper.toResponse(e);
  }

  @Override
  @Transactional
  @Observed(name = "order.process")
  public OrderResponse process(UUID id) {
    OrderEntity e = find(id);
    if (e.getStatus() != OrderStatus.CREATED)
      throw new IllegalStateException("Only CREATED orders can be processed");
    e.setStatus(OrderStatus.PROCESSED);
    metrics.orderProcessed();
    return mapper.toResponse(e);
  }

  @Override
  @Transactional
  @Observed(name = "order.payment.failure")
  public OrderResponse failPayment(UUID id) {
    OrderEntity e = find(id);
    if (e.getStatus() != OrderStatus.CREATED)
      throw new IllegalStateException("Only CREATED orders can enter payment failure");
    e.setStatus(OrderStatus.PAYMENT_FAILED);
    metrics.paymentFailed();
    return mapper.toResponse(e);
  }

  @Override
  @Transactional(readOnly = true)
  public OrderResponse get(UUID id) {
    return mapper.toResponse(find(id));
  }

  @Override
  @Transactional(readOnly = true)
  public List<OrderResponse> list() {
    return repository.findAll().stream().map(mapper::toResponse).toList();
  }

  private OrderEntity find(UUID id) {
    return repository
        .findById(Objects.requireNonNull(id))
        .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
  }
}
