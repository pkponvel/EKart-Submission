package com.ecommerce.notification.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class MockEmailSender implements EmailSender {

    @Override
    public boolean send(String recipient, String subject, String body) {
        if (recipient != null && recipient.contains("fail")) {
            log.error("Failed to send email to: {}", recipient);
            return false;
        }
        log.info("===== SENDING EMAIL =====");
        log.info("To: {}", recipient);
        log.info("Subject: {}", subject);
        log.info("Body: {}", body);
        log.info("=========================");
        return true;
    }
}
