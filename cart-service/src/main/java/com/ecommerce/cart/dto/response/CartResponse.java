package com.ecommerce.cart.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record CartResponse(
    String id,
    String userId,
    String status,
    List<CartItemResponse> items,
    BigDecimal subtotal,
    String currency,
    int totalItems,
    Instant updatedAt
) {
    public record CartItemResponse(
        String id,
        String productId,
        String sku,
        String productName,
        String imageUrl,
        BigDecimal unitPrice,
        String currency,
        int quantity,
        BigDecimal lineTotal,
        Instant addedAt
    ) {}
}
