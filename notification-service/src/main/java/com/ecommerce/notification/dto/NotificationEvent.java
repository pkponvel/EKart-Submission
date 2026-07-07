package com.ecommerce.notification.dto;

import java.util.Map;

public record NotificationEvent(
        String eventId,
        String eventType,
        String recipient,
        Map<String, String> payload
) {}
