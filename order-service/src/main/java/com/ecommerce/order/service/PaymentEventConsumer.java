package com.ecommerce.order.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class PaymentEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(PaymentEventConsumer.class);

    private final OrderService orderService;

    public PaymentEventConsumer(OrderService orderService) {
        this.orderService = orderService;
    }

    @KafkaListener(topics = "payment.succeeded.v1", groupId = "order-service-group")
    public void handlePaymentSucceeded(Map<String, Object> event) {
        try {
            String orderId = extractOrderId(event);
            if (orderId != null) {
                log.info("Processing payment.succeeded for order: {}", orderId);
                orderService.handlePaymentSucceeded(orderId);
            }
        } catch (Exception e) {
            log.error("Error processing payment.succeeded event: {}", e.getMessage(), e);
        }
    }

    @KafkaListener(topics = "payment.failed.v1", groupId = "order-service-group")
    public void handlePaymentFailed(Map<String, Object> event) {
        try {
            String orderId = extractOrderId(event);
            if (orderId != null) {
                log.info("Processing payment.failed for order: {}", orderId);
                orderService.handlePaymentFailed(orderId);
            }
        } catch (Exception e) {
            log.error("Error processing payment.failed event: {}", e.getMessage(), e);
        }
    }

    @SuppressWarnings("unchecked")
    private String extractOrderId(Map<String, Object> event) {
        Object payload = event.get("payload");
        if (payload instanceof Map) {
            return (String) ((Map<String, Object>) payload).get("orderId");
        }
        return (String) event.get("partitionKey");
    }
}
