package com.enterprise.observability.controller;

import com.enterprise.observability.dto.*;
import com.enterprise.observability.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/v1/orders")
@Tag(name = "Orders", description = "Order lifecycle operations")
@SecurityRequirement(name = "basicAuth")
public class OrderController {
  static final int MAX_PAGE_SIZE = 100;

  private final OrderService service;

  public OrderController(OrderService service) {
    this.service = service;
  }

  @PostMapping
  @Operation(summary = "Create an order")
  public ResponseEntity<OrderResponse> create(@Valid @RequestBody CreateOrderRequest request) {
    OrderResponse order = service.create(request);
    var location =
        ServletUriComponentsBuilder.fromCurrentRequest()
            .path("/{id}")
            .buildAndExpand(order.id())
            .toUri();
    return ResponseEntity.created(location).body(order);
  }

  @PostMapping("/{id}/process")
  @Operation(summary = "Mark a CREATED order as processed")
  public OrderResponse process(@PathVariable UUID id) {
    return service.process(id);
  }

  @PostMapping("/{id}/payment-failure")
  @Operation(summary = "Mark a CREATED order as payment failed")
  public OrderResponse paymentFailure(@PathVariable UUID id) {
    return service.failPayment(id);
  }

  @GetMapping("/{id}")
  @Operation(summary = "Get an order by id")
  public OrderResponse get(@PathVariable UUID id) {
    return service.get(id);
  }

  @GetMapping
  @Operation(summary = "List orders, newest first")
  public PageResponse<OrderResponse> list(
      @RequestParam(defaultValue = "0") @Min(0) int page,
      @RequestParam(defaultValue = "20") @Min(1) @Max(MAX_PAGE_SIZE) int size) {
    return service.list(PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt")));
  }
}
