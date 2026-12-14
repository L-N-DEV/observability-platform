package com.enterprise.observability.service.impl;

import com.enterprise.observability.dto.*;
import com.enterprise.observability.entity.OrderEntity;
import com.enterprise.observability.exception.ResourceNotFoundException;
import com.enterprise.observability.mapper.OrderMapper;
import com.enterprise.observability.observability.metrics.BusinessMetrics;
import com.enterprise.observability.repository.OrderRepository;
import com.enterprise.observability.service.OrderService;
import io.micrometer.observation.annotation.Observed;
import java.util.Objects;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderServiceImpl implements OrderService {
  private static final Logger log = LoggerFactory.getLogger(OrderServiceImpl.class);

  private final OrderRepository repository;
  private final OrderMapper mapper;
  private final BusinessMetrics metrics;

  public OrderServiceImpl(OrderRepository repository, OrderMapper mapper, BusinessMetrics metrics) {
    this.repository = repository;
    this.mapper = mapper;
    this.metrics = metrics;
  }

  @Override
  @Transactional
  @Observed(name = "order.create")
  public OrderResponse create(CreateOrderRequest request) {
    OrderEntity saved = repository.save(Objects.requireNonNull(mapper.toEntity(request)));
    metrics.orderCreated(request.amount().doubleValue());
    log.info("Order created orderId={}", saved.getId());
    return mapper.toResponse(saved);
  }

  @Override
  @Transactional
  @Observed(name = "order.process")
  public OrderResponse process(UUID id) {
    OrderEntity order = find(id);
    order.markProcessed();
    metrics.orderProcessed();
    log.info("Order processed orderId={}", id);
    return mapper.toResponse(order);
  }

  @Override
  @Transactional
  @Observed(name = "order.payment.failure")
  public OrderResponse failPayment(UUID id) {
    OrderEntity order = find(id);
    order.markPaymentFailed();
    metrics.paymentFailed();
    log.warn("Order payment failed orderId={}", id);
    return mapper.toResponse(order);
  }

  @Override
  @Transactional(readOnly = true)
  public OrderResponse get(UUID id) {
    return mapper.toResponse(find(id));
  }

  @Override
  @Transactional(readOnly = true)
  public PageResponse<OrderResponse> list(Pageable pageable) {
    return PageResponse.from(
        repository.findAll(Objects.requireNonNull(pageable)), mapper::toResponse);
  }

  private OrderEntity find(UUID id) {
    return repository
        .findById(Objects.requireNonNull(id))
        .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
  }
}
