package com.ecommerce.notification.kafka;

import com.ecommerce.notification.domain.entity.NotificationLog;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationEventPublisher {

    private static final String SENT_TOPIC = "notification.sent.v1";
    private static final String FAILED_TOPIC = "notification.failed.v1";

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    public void publishSentEvent(NotificationLog notificationLog) {
        publish(SENT_TOPIC, notificationLog);
    }

    public void publishFailedEvent(NotificationLog notificationLog) {
        publish(FAILED_TOPIC, notificationLog);
    }

    private void publish(String topic, NotificationLog notificationLog) {
        try {
            Map<String, Object> event = new HashMap<>();
            event.put("notificationId", notificationLog.getId());
            event.put("recipient", notificationLog.getRecipient());
            event.put("channel", notificationLog.getChannel().name());
            event.put("status", notificationLog.getStatus().name());
            event.put("eventId", notificationLog.getEventId());

            String message = objectMapper.writeValueAsString(event);
            kafkaTemplate.send(topic, notificationLog.getId(), message);
            log.debug("Published event to {}: {}", topic, message);
        } catch (Exception e) {
            log.error("Failed to publish event to topic {}: {}", topic, e.getMessage());
        }
    }
}
