package com.enterprise.observability.controller;

import com.enterprise.observability.dto.*;
import com.enterprise.observability.service.OrderService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.*;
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
    return ResponseEntity.created(URI.create("/api/v1/orders/" + o.id())).body(o);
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
