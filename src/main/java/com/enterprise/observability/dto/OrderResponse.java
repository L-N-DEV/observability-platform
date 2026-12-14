package com.enterprise.observability.dto;

import com.enterprise.observability.entity.OrderStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record OrderResponse(
    UUID id, String customerReference, BigDecimal amount, OrderStatus status, Instant createdAt) {}
