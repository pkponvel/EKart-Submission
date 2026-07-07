package com.ecommerce.cart.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Snapshot of cart at checkout time, used by Order Service.
 */
public record CartSnapshotResponse(
    String cartId,
    String userId,
    List<CartItemSnapshot> items,
    BigDecimal subtotal,
    String currency,
    Instant snapshotAt
) {
    public record CartItemSnapshot(
        String productId,
        String sku,
        String productName,
        String imageUrl,
        BigDecimal unitPrice,
        String currency,
        int quantity,
        BigDecimal lineTotal
    ) {}
}
