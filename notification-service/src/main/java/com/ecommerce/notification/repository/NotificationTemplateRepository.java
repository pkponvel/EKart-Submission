package com.ecommerce.notification.repository;

import com.ecommerce.notification.domain.entity.NotificationTemplate;
import com.ecommerce.notification.domain.enumtype.TemplateType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface NotificationTemplateRepository extends JpaRepository<NotificationTemplate, String> {
    Optional<NotificationTemplate> findByTemplateTypeAndActiveTrue(TemplateType templateType);
}
