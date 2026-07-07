package com.ecommerce.auth.scheduler;

import com.ecommerce.auth.domain.entity.OutboxEvent;
import com.ecommerce.auth.domain.event.EventEnvelope;
import com.ecommerce.auth.repository.OutboxEventRepository;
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
            "USER_REGISTERED", "user.registered.v1",
            "USER_PROFILE_UPDATED", "user.profile.updated.v1",
            "USER_PASSWORD_RESET_REQUESTED", "user.password.reset.requested.v1",
            "USER_PASSWORD_RESET_COMPLETED", "user.password.reset.completed.v1"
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
            String topic = EVENT_TO_TOPIC.getOrDefault(event.getEventType(), "user.unknown.v1");

            EventEnvelope envelope = new EventEnvelope(
                    event.getId(),
                    event.getEventType(),
                    event.getEventVersion(),
                    "user-auth-service",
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
                break; // Preserve ordering
            }
        }
    }
}
