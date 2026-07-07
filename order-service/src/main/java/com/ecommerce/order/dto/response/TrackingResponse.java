package com.ecommerce.order.dto.response;

import java.time.Instant;
import java.util.List;

public record TrackingResponse(
    String orderId,
    String orderNumber,
    String currentStatus,
    ShipmentInfo shipment,
    List<StatusHistoryEntry> history
) {
    public record ShipmentInfo(
        String carrier,
        String trackingNumber,
        String status,
        Instant shippedAt,
        Instant deliveredAt
    ) {}

    public record StatusHistoryEntry(
        String oldStatus,
        String newStatus,
        String reason,
        Instant changedAt
    ) {}
}
