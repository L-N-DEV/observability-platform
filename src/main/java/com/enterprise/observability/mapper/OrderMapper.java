package com.enterprise.observability.mapper;

import com.enterprise.observability.dto.CreateOrderRequest;
import com.enterprise.observability.dto.OrderResponse;
import com.enterprise.observability.entity.OrderEntity;
import org.mapstruct.Mapper;

/**
 * Maps between the order API contract and the persistence model. MapStruct generates the
 * implementation ({@code OrderMapperImpl}) at compile time: plain method calls, no reflection.
 *
 * <p>The entity is built through its public constructor, so server-owned fields (id, status,
 * createdAt, version) can never be set from a client request.
 */
@Mapper(config = CentralMapperConfig.class)
public interface OrderMapper {

  OrderEntity toEntity(CreateOrderRequest request);

  OrderResponse toResponse(OrderEntity order);
}
