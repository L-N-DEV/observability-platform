package com.enterprise.observability.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.enterprise.observability.dto.CreateOrderRequest;
import com.enterprise.observability.entity.OrderEntity;
import com.enterprise.observability.entity.OrderStatus;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

class OrderMapperTest {
  private final OrderMapper mapper = Mappers.getMapper(OrderMapper.class);

  @Test
  void requestBecomesNewCreatedOrder() {
    OrderEntity entity =
        mapper.toEntity(new CreateOrderRequest("customer-a", new BigDecimal("12.50")));

    assertThat(entity.getCustomerReference()).isEqualTo("customer-a");
    assertThat(entity.getAmount()).isEqualByComparingTo("12.50");
    assertThat(entity.getStatus()).isEqualTo(OrderStatus.CREATED);
    assertThat(entity.getCreatedAt()).isNotNull();
    assertThat(entity.getId()).as("id is assigned by the database, never the client").isNull();
  }

  @Test
  void entityMapsToResponse() {
    var entity = new OrderEntity("customer-b", BigDecimal.TEN);
    entity.markProcessed();

    var response = mapper.toResponse(entity);

    assertThat(response.customerReference()).isEqualTo("customer-b");
    assertThat(response.amount()).isEqualByComparingTo("10");
    assertThat(response.status()).isEqualTo(OrderStatus.PROCESSED);
    assertThat(response.createdAt()).isEqualTo(entity.getCreatedAt());
  }

  @Test
  void nullInputMapsToNull() {
    assertThat(mapper.toEntity(null)).isNull();
    assertThat(mapper.toResponse(null)).isNull();
  }
}
