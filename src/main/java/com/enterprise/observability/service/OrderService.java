package com.enterprise.observability.service;

import com.enterprise.observability.dto.*;
import java.util.UUID;
import org.springframework.data.domain.Pageable;

public interface OrderService {
  OrderResponse create(CreateOrderRequest request);

  OrderResponse process(UUID id);

  OrderResponse failPayment(UUID id);

  OrderResponse get(UUID id);

  PageResponse<OrderResponse> list(Pageable pageable);
}
