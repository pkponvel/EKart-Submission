package com.ecommerce.notification.service;

import com.ecommerce.notification.domain.entity.NotificationLog;
import com.ecommerce.notification.domain.entity.NotificationTemplate;
import com.ecommerce.notification.domain.enumtype.NotificationChannel;
import com.ecommerce.notification.domain.enumtype.NotificationStatus;
import com.ecommerce.notification.domain.enumtype.TemplateType;
import com.ecommerce.notification.dto.NotificationEvent;
import com.ecommerce.notification.kafka.NotificationEventPublisher;
import com.ecommerce.notification.repository.NotificationLogRepository;
import com.ecommerce.notification.repository.NotificationTemplateRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private NotificationTemplateRepository templateRepository;

    @Mock
    private NotificationLogRepository logRepository;

    @Mock
    private TemplateRenderer templateRenderer;

    @Mock
    private EmailSender emailSender;

    @Mock
    private NotificationEventPublisher eventPublisher;

    @InjectMocks
    private NotificationService notificationService;

    private NotificationTemplate template;

    @BeforeEach
    void setUp() {
        template = NotificationTemplate.builder()
                .id("template-1")
                .templateType(TemplateType.WELCOME)
                .channel(NotificationChannel.EMAIL)
                .subjectTemplate("Welcome {{name}}")
                .bodyTemplate("Hello {{name}}, welcome!")
                .active(true)
                .build();
    }

    @Test
    void processNotification_success() {
        NotificationEvent event = new NotificationEvent("evt-1", "WELCOME", "user@test.com", Map.of("name", "John"));

        when(logRepository.findByEventId("evt-1")).thenReturn(Optional.empty());
        when(templateRepository.findByTemplateTypeAndActiveTrue(TemplateType.WELCOME)).thenReturn(Optional.of(template));
        when(templateRenderer.render(anyString(), any())).thenReturn("rendered");
        when(emailSender.send(anyString(), anyString(), anyString())).thenReturn(true);
        when(logRepository.save(any(NotificationLog.class))).thenAnswer(invocation -> {
            NotificationLog log = invocation.getArgument(0);
            if (log.getId() == null) log.setId("log-1");
            return log;
        });

        notificationService.processNotification(event, TemplateType.WELCOME);

        ArgumentCaptor<NotificationLog> captor = ArgumentCaptor.forClass(NotificationLog.class);
        verify(logRepository, times(2)).save(captor.capture());
        NotificationLog savedLog = captor.getAllValues().get(1);
        assertThat(savedLog.getStatus()).isEqualTo(NotificationStatus.SENT);
        assertThat(savedLog.getSentAt()).isNotNull();
        verify(eventPublisher).publishSentEvent(any(NotificationLog.class));
    }

    @Test
    void processNotification_duplicateEventId() {
        NotificationEvent event = new NotificationEvent("evt-1", "WELCOME", "user@test.com", Map.of("name", "John"));
        NotificationLog existingLog = NotificationLog.builder().id("existing-log").eventId("evt-1").build();

        when(logRepository.findByEventId("evt-1")).thenReturn(Optional.of(existingLog));

        notificationService.processNotification(event, TemplateType.WELCOME);

        verify(templateRepository, never()).findByTemplateTypeAndActiveTrue(any());
        verify(emailSender, never()).send(anyString(), anyString(), anyString());
    }

    @Test
    void processNotification_templateNotFound() {
        NotificationEvent event = new NotificationEvent("evt-2", "WELCOME", "user@test.com", Map.of("name", "John"));

        when(logRepository.findByEventId("evt-2")).thenReturn(Optional.empty());
        when(templateRepository.findByTemplateTypeAndActiveTrue(TemplateType.WELCOME)).thenReturn(Optional.empty());

        notificationService.processNotification(event, TemplateType.WELCOME);

        verify(emailSender, never()).send(anyString(), anyString(), anyString());
        verify(logRepository, never()).save(any());
    }

    @Test
    void processNotification_sendFails() {
        NotificationEvent event = new NotificationEvent("evt-3", "WELCOME", "fail@test.com", Map.of("name", "John"));

        when(logRepository.findByEventId("evt-3")).thenReturn(Optional.empty());
        when(templateRepository.findByTemplateTypeAndActiveTrue(TemplateType.WELCOME)).thenReturn(Optional.of(template));
        when(templateRenderer.render(anyString(), any())).thenReturn("rendered");
        when(emailSender.send(anyString(), anyString(), anyString())).thenReturn(false);
        when(logRepository.save(any(NotificationLog.class))).thenAnswer(invocation -> {
            NotificationLog log = invocation.getArgument(0);
            if (log.getId() == null) log.setId("log-2");
            return log;
        });

        notificationService.processNotification(event, TemplateType.WELCOME);

        ArgumentCaptor<NotificationLog> captor = ArgumentCaptor.forClass(NotificationLog.class);
        verify(logRepository, times(2)).save(captor.capture());
        NotificationLog savedLog = captor.getAllValues().get(1);
        assertThat(savedLog.getStatus()).isEqualTo(NotificationStatus.FAILED);
        assertThat(savedLog.getFailureReason()).isNotNull();
        assertThat(savedLog.getDeliveryAttempts()).hasSize(1);
        assertThat(savedLog.getDeliveryAttempts().get(0).getStatus()).isEqualTo(NotificationStatus.FAILED);
        verify(eventPublisher).publishFailedEvent(any(NotificationLog.class));
    }

    @Test
    void processNotification_noEventId() {
        NotificationEvent event = new NotificationEvent(null, "WELCOME", "user@test.com", Map.of("name", "John"));

        when(templateRepository.findByTemplateTypeAndActiveTrue(TemplateType.WELCOME)).thenReturn(Optional.of(template));
        when(templateRenderer.render(anyString(), any())).thenReturn("rendered");
        when(emailSender.send(anyString(), anyString(), anyString())).thenReturn(true);
        when(logRepository.save(any(NotificationLog.class))).thenAnswer(invocation -> {
            NotificationLog log = invocation.getArgument(0);
            if (log.getId() == null) log.setId("log-3");
            return log;
        });

        notificationService.processNotification(event, TemplateType.WELCOME);

        verify(logRepository, never()).findByEventId(any());
        verify(emailSender).send(eq("user@test.com"), anyString(), anyString());
        verify(eventPublisher).publishSentEvent(any(NotificationLog.class));
    }
}
