package com.ecommerce.notification.repository;

import com.ecommerce.notification.domain.entity.NotificationLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface NotificationLogRepository extends JpaRepository<NotificationLog, String> {
    Optional<NotificationLog> findByEventId(String eventId);
}
