package com.ecommerce.notification.dto;

import java.time.Instant;

public record NotificationResponse(
        String id,
        String recipient,
        String channel,
        String status,
        String eventId,
        Instant sentAt,
        Instant createdAt
) {}
