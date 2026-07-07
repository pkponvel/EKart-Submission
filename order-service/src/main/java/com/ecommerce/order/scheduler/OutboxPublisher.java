package com.ecommerce.order.scheduler;

import com.ecommerce.order.domain.entity.OutboxEvent;
import com.ecommerce.order.repository.OutboxEventRepository;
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
            "ORDER_CREATED", "order.created.v1",
            "ORDER_CONFIRMED", "order.confirmed.v1",
            "ORDER_CANCELLED", "order.cancelled.v1",
            "ORDER_SHIPPED", "order.shipped.v1",
            "ORDER_DELIVERED", "order.delivered.v1"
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
            String topic = EVENT_TO_TOPIC.getOrDefault(event.getEventType(), "order.unknown.v1");
            try {
                Map<String, Object> envelope = Map.of(
                        "eventId", event.getId(),
                        "eventType", event.getEventType(),
                        "eventVersion", event.getEventVersion(),
                        "source", "order-service",
                        "occurredAt", event.getOccurredAt().toString(),
                        "partitionKey", event.getAggregateId(),
                        "payload", event.getPayload()
                );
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
