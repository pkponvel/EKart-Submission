package com.ecommerce.catalog.domain.event;

import java.time.Instant;

public record EventEnvelope(
    String eventId,
    String eventType,
    String eventVersion,
    String source,
    Instant occurredAt,
    String partitionKey,
    Object payload
) {}
