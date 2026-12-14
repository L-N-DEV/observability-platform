package com.enterprise.observability.controller;

import com.enterprise.observability.dto.*;
import com.enterprise.observability.service.OrderService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/orders")
public class OrderController {
  private final OrderService service;

  public OrderController(OrderService s) {
    service = s;
  }

  @PostMapping
  public ResponseEntity<OrderResponse> create(@Valid @RequestBody CreateOrderRequest r) {
    OrderResponse o = service.create(r);
    URI location = Objects.requireNonNull(URI.create("/api/v1/orders/" + o.id()));
    return ResponseEntity.created(location).body(o);
  }

  @PostMapping("/{id}/process")
  public OrderResponse process(@PathVariable UUID id) {
    return service.process(id);
  }

  @PostMapping("/{id}/payment-failure")
  public OrderResponse paymentFailure(@PathVariable UUID id) {
    return service.failPayment(id);
  }

  @GetMapping("/{id}")
  public OrderResponse get(@PathVariable UUID id) {
    return service.get(id);
  }

  @GetMapping
  public List<OrderResponse> list() {
    return service.list();
  }
}
