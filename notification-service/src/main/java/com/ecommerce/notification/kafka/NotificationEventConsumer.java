package com.ecommerce.notification.kafka;

import com.ecommerce.notification.domain.enumtype.TemplateType;
import com.ecommerce.notification.dto.NotificationEvent;
import com.ecommerce.notification.service.NotificationService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationEventConsumer {

    private final NotificationService notificationService;
    private final ObjectMapper objectMapper;

    @KafkaListener(topics = "user.registered.v1", groupId = "notification-service-group")
    public void handleUserRegistered(String message) {
        processEvent(message, TemplateType.WELCOME);
    }

    @KafkaListener(topics = "user.password.reset.requested.v1", groupId = "notification-service-group")
    public void handlePasswordResetRequested(String message) {
        processEvent(message, TemplateType.PASSWORD_RESET);
    }

    @KafkaListener(topics = "order.created.v1", groupId = "notification-service-group")
    public void handleOrderCreated(String message) {
        processEvent(message, TemplateType.ORDER_CONFIRMATION);
    }

    @KafkaListener(topics = "order.confirmed.v1", groupId = "notification-service-group")
    public void handleOrderConfirmed(String message) {
        processEvent(message, TemplateType.ORDER_CONFIRMATION);
    }

    @KafkaListener(topics = "order.shipped.v1", groupId = "notification-service-group")
    public void handleOrderShipped(String message) {
        processEvent(message, TemplateType.ORDER_SHIPPED);
    }

    @KafkaListener(topics = "payment.succeeded.v1", groupId = "notification-service-group")
    public void handlePaymentSucceeded(String message) {
        processEvent(message, TemplateType.PAYMENT_RECEIPT);
    }

    @KafkaListener(topics = "payment.failed.v1", groupId = "notification-service-group")
    public void handlePaymentFailed(String message) {
        processEvent(message, TemplateType.PAYMENT_FAILED);
    }

    private void processEvent(String message, TemplateType templateType) {
        try {
            log.debug("Received event for template {}: {}", templateType, message);
            Map<String, Object> eventData = objectMapper.readValue(message, new TypeReference<>() {});

            String eventId = getStringValue(eventData, "eventId");
            String recipient = getStringValue(eventData, "recipient");

            // Convert all values to string map for payload
            Map<String, String> payload = new HashMap<>();
            for (Map.Entry<String, Object> entry : eventData.entrySet()) {
                if (entry.getValue() != null) {
                    payload.put(entry.getKey(), entry.getValue().toString());
                }
            }

            NotificationEvent event = new NotificationEvent(eventId, templateType.name(), recipient, payload);
            notificationService.processNotification(event, templateType);
        } catch (Exception e) {
            log.error("Error processing event for template {}: {}", templateType, e.getMessage(), e);
        }
    }

    private String getStringValue(Map<String, Object> map, String key) {
        Object value = map.get(key);
        return value != null ? value.toString() : null;
    }
}
