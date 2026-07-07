package com.ecommerce.catalog.scheduler;

import com.ecommerce.catalog.domain.entity.OutboxEvent;
import com.ecommerce.catalog.domain.event.EventEnvelope;
import com.ecommerce.catalog.repository.OutboxEventRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Component
public class OutboxPublisher {

    private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);

    private static final Map<String, String> EVENT_TO_TOPIC = Map.of(
            "PRODUCT_CREATED", "product.created.v1",
            "PRODUCT_UPDATED", "product.updated.v1",
            "PRODUCT_DELETED", "product.deleted.v1",
            "PRODUCT_INVENTORY_CHANGED", "product.inventory.changed.v1",
            "PRODUCT_PRICE_CHANGED", "product.price.changed.v1"
    );

    private final OutboxEventRepository outboxEventRepository;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    public OutboxPublisher(OutboxEventRepository outboxEventRepository,
                           KafkaTemplate<String, Object> kafkaTemplate) {
        this.outboxEventRepository = outboxEventRepository;
        this.kafkaTemplate = kafkaTemplate;
    }

    @Scheduled(fixedDelay = 5000)
    @Transactional
    public void publishPendingEvents() {
        List<OutboxEvent> events = outboxEventRepository.findByPublishedAtIsNullOrderByOccurredAtAsc();

        for (OutboxEvent event : events) {
            String topic = EVENT_TO_TOPIC.getOrDefault(event.getEventType(), "product.unknown.v1");

            EventEnvelope envelope = new EventEnvelope(
                    event.getId(),
                    event.getEventType(),
                    event.getEventVersion(),
                    "product-catalog-service",
                    event.getOccurredAt(),
                    event.getAggregateId(),
                    event.getPayload()
            );

            try {
                kafkaTemplate.send(topic, event.getAggregateId(), envelope);
                event.setPublishedAt(Instant.now());
                outboxEventRepository.save(event);
                log.info("Published event {} to topic {}", event.getId(), topic);
            } catch (Exception e) {
                log.error("Failed to publish event {}: {}", event.getId(), e.getMessage());
                break;
            }
        }
    }
}
