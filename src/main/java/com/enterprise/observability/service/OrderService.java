package com.enterprise.observability.service;

import com.enterprise.observability.dto.*;
import java.util.List;
import java.util.UUID;

public interface OrderService {
  OrderResponse create(CreateOrderRequest r);

  OrderResponse process(UUID id);

  OrderResponse failPayment(UUID id);

  OrderResponse get(UUID id);

  List<OrderResponse> list();
}
