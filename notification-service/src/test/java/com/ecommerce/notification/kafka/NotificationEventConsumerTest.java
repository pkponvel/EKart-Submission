package com.ecommerce.notification.kafka;

import com.ecommerce.notification.domain.enumtype.TemplateType;
import com.ecommerce.notification.dto.NotificationEvent;
import com.ecommerce.notification.service.NotificationService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.Field;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationEventConsumerTest {

    @Mock
    private NotificationService notificationService;

    private NotificationEventConsumer consumer;

    @BeforeEach
    void setUp() throws Exception {
        ObjectMapper objectMapper = new ObjectMapper();
        consumer = new NotificationEventConsumer(notificationService, objectMapper);
    }

    @Test
    void handleUserRegistered_callsService() {
        String message = """
                {"eventId":"evt-100","recipient":"newuser@test.com","name":"Alice"}
                """;

        consumer.handleUserRegistered(message);

        ArgumentCaptor<NotificationEvent> captor = ArgumentCaptor.forClass(NotificationEvent.class);
        verify(notificationService).processNotification(captor.capture(), eq(TemplateType.WELCOME));
        NotificationEvent event = captor.getValue();
        assertThat(event.eventId()).isEqualTo("evt-100");
        assertThat(event.recipient()).isEqualTo("newuser@test.com");
        assertThat(event.payload()).containsEntry("name", "Alice");
    }

    @Test
    void handlePaymentSucceeded_callsService() {
        String message = """
                {"eventId":"evt-200","recipient":"buyer@test.com","amount":"99.99","orderId":"ORD-1"}
                """;

        consumer.handlePaymentSucceeded(message);

        ArgumentCaptor<NotificationEvent> captor = ArgumentCaptor.forClass(NotificationEvent.class);
        verify(notificationService).processNotification(captor.capture(), eq(TemplateType.PAYMENT_RECEIPT));
        NotificationEvent event = captor.getValue();
        assertThat(event.eventId()).isEqualTo("evt-200");
        assertThat(event.recipient()).isEqualTo("buyer@test.com");
        assertThat(event.payload()).containsEntry("amount", "99.99");
    }

    @Test
    void handleInvalidJson_doesNotThrow() {
        String malformedJson = "this is not json {{{";

        assertThatNoException().isThrownBy(() -> consumer.handleUserRegistered(malformedJson));
        verify(notificationService, never()).processNotification(any(), any());
    }
}
