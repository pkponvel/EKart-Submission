package com.ecommerce.payment.scheduler;

import com.ecommerce.payment.domain.entity.OutboxEvent;
import com.ecommerce.payment.repository.OutboxEventRepository;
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
            "PAYMENT_INITIATED", "payment.initiated.v1",
            "PAYMENT_SUCCEEDED", "payment.succeeded.v1",
            "PAYMENT_FAILED", "payment.failed.v1",
            "PAYMENT_REFUNDED", "payment.refunded.v1"
    );

    private final OutboxEventRepository outboxEventRepository;
    private final KafkaTemplate<String, String> kafkaTemplate;

    public OutboxPublisher(OutboxEventRepository outboxEventRepository,
                           KafkaTemplate<String, String> kafkaTemplate) {
        this.outboxEventRepository = outboxEventRepository;
        this.kafkaTemplate = kafkaTemplate;
    }

    @Scheduled(fixedDelay = 5000)
    @Transactional
    public void publishPendingEvents() {
        List<OutboxEvent> events = outboxEventRepository.findByPublishedAtIsNullOrderByOccurredAtAsc();
        for (OutboxEvent event : events) {
            String topic = EVENT_TO_TOPIC.getOrDefault(event.getEventType(), "payment.unknown.v1");
            try {
                kafkaTemplate.send(topic, event.getAggregateId(), event.getPayload());
                event.setPublishedAt(Instant.now());
                outboxEventRepository.save(event);
                log.debug("Published event {} to topic {}", event.getId(), topic);
            } catch (Exception e) {
                log.error("Failed to publish outbox event {}: {}", event.getId(), e.getMessage());
                break;
            }
        }
    }
}
