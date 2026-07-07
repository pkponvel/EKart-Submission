package com.ecommerce.order.dto.response;

import java.math.BigDecimal;
import java.time.Instant;

public record OrderSummaryResponse(
    String id,
    String orderNumber,
    String status,
    BigDecimal totalAmount,
    String currency,
    int itemCount,
    Instant createdAt
) {}
