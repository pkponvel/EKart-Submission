package com.ecommerce.notification.service;

public interface EmailSender {
    boolean send(String recipient, String subject, String body);
}
