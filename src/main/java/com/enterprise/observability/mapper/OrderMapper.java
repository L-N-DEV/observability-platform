package com.enterprise.observability.mapper;

import com.enterprise.observability.dto.*;
import com.enterprise.observability.entity.OrderEntity;
import org.springframework.stereotype.Component;

@Component
public class OrderMapper {
  public OrderEntity toEntity(CreateOrderRequest r) {
    return new OrderEntity(r.customerReference(), r.amount());
  }

  public OrderResponse toResponse(OrderEntity o) {
    return new OrderResponse(
        o.getId(), o.getCustomerReference(), o.getAmount(), o.getStatus(), o.getCreatedAt());
  }
}
