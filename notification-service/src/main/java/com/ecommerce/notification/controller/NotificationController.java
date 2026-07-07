package com.ecommerce.notification.controller;

import com.ecommerce.notification.domain.entity.NotificationLog;
import com.ecommerce.notification.dto.NotificationResponse;
import com.ecommerce.notification.repository.NotificationLogRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationLogRepository notificationLogRepository;

    @GetMapping("/{id}")
    public ResponseEntity<NotificationResponse> getNotification(@PathVariable String id) {
        return notificationLogRepository.findById(id)
                .map(this::toResponse)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    private NotificationResponse toResponse(NotificationLog log) {
        return new NotificationResponse(
                log.getId(),
                log.getRecipient(),
                log.getChannel().name(),
                log.getStatus().name(),
                log.getEventId(),
                log.getSentAt(),
                log.getCreatedAt()
        );
    }
}
