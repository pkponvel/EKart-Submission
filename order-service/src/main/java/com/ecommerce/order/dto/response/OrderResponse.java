package com.ecommerce.order.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record OrderResponse(
    String id,
    String orderNumber,
    String status,
    BigDecimal subtotal,
    BigDecimal taxAmount,
    BigDecimal shippingAmount,
    BigDecimal discountAmount,
    BigDecimal totalAmount,
    String currency,
    List<OrderItemResponse> items,
    List<AddressSnapshotResponse> addresses,
    Instant createdAt
) {
    public record OrderItemResponse(
        String id,
        String productId,
        String sku,
        String productName,
        String imageUrl,
        BigDecimal unitPrice,
        int quantity,
        BigDecimal lineTotal
    ) {}

    public record AddressSnapshotResponse(
        String type,
        String recipientName,
        String phoneNumber,
        String line1,
        String line2,
        String city,
        String state,
        String postalCode,
        String country
    ) {}
}
