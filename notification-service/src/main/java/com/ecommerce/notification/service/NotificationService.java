package com.ecommerce.notification.service;

import com.ecommerce.notification.domain.entity.NotificationDeliveryAttempt;
import com.ecommerce.notification.domain.entity.NotificationLog;
import com.ecommerce.notification.domain.entity.NotificationTemplate;
import com.ecommerce.notification.domain.enumtype.NotificationChannel;
import com.ecommerce.notification.domain.enumtype.NotificationStatus;
import com.ecommerce.notification.domain.enumtype.TemplateType;
import com.ecommerce.notification.dto.NotificationEvent;
import com.ecommerce.notification.kafka.NotificationEventPublisher;
import com.ecommerce.notification.repository.NotificationLogRepository;
import com.ecommerce.notification.repository.NotificationTemplateRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationTemplateRepository templateRepository;
    private final NotificationLogRepository logRepository;
    private final TemplateRenderer templateRenderer;
    private final EmailSender emailSender;
    private final NotificationEventPublisher eventPublisher;

    @Transactional
    public void processNotification(NotificationEvent event, TemplateType templateType) {
        // Idempotency check
        if (event.eventId() != null) {
            Optional<NotificationLog> existing = logRepository.findByEventId(event.eventId());
            if (existing.isPresent()) {
                log.info("Notification already processed for eventId: {}", event.eventId());
                return;
            }
        }

        // Look up template
        Optional<NotificationTemplate> templateOpt = templateRepository.findByTemplateTypeAndActiveTrue(templateType);
        if (templateOpt.isEmpty()) {
            log.warn("No active template found for type: {}", templateType);
            return;
        }

        NotificationTemplate template = templateOpt.get();
        Map<String, String> payload = event.payload() != null ? event.payload() : Map.of();

        // Render template
        String subject = templateRenderer.render(template.getSubjectTemplate(), payload);
        String body = templateRenderer.render(template.getBodyTemplate(), payload);

        // Create notification log
        NotificationLog notificationLog = NotificationLog.builder()
                .template(template)
                .recipient(event.recipient())
                .channel(template.getChannel())
                .status(NotificationStatus.PENDING)
                .eventId(event.eventId())
                .payload(payload.toString())
                .build();
        notificationLog = logRepository.save(notificationLog);

        // Send notification
        boolean success = false;
        String failureReason = null;

        try {
            if (template.getChannel() == NotificationChannel.EMAIL) {
                success = emailSender.send(event.recipient(), subject, body);
                if (!success) {
                    failureReason = "Email sending failed for recipient: " + event.recipient();
                }
            } else {
                log.warn("Channel {} not yet implemented", template.getChannel());
                failureReason = "Channel not implemented: " + template.getChannel();
            }
        } catch (Exception e) {
            log.error("Error sending notification", e);
            failureReason = e.getMessage();
        }

        // Record delivery attempt
        NotificationDeliveryAttempt attempt = NotificationDeliveryAttempt.builder()
                .notificationLog(notificationLog)
                .attemptNumber(1)
                .status(success ? NotificationStatus.SENT : NotificationStatus.FAILED)
                .providerResponse(success ? "OK" : failureReason)
                .attemptedAt(Instant.now())
                .build();
        notificationLog.getDeliveryAttempts().add(attempt);

        // Update log status
        if (success) {
            notificationLog.setStatus(NotificationStatus.SENT);
            notificationLog.setSentAt(Instant.now());
        } else {
            notificationLog.setStatus(NotificationStatus.FAILED);
            notificationLog.setFailureReason(failureReason);
        }
        logRepository.save(notificationLog);

        // Publish result event
        if (success) {
            eventPublisher.publishSentEvent(notificationLog);
        } else {
            eventPublisher.publishFailedEvent(notificationLog);
        }

        log.info("Notification processed: id={}, status={}", notificationLog.getId(), notificationLog.getStatus());
    }
}
