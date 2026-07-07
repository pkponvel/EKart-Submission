package com.ecommerce.notification.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class MockEmailSenderTest {

    private MockEmailSender sender;

    @BeforeEach
    void setUp() {
        sender = new MockEmailSender();
    }

    @Test
    void send_success() {
        boolean result = sender.send("user@example.com", "Subject", "Body");
        assertThat(result).isTrue();
    }

    @Test
    void send_failure() {
        boolean result = sender.send("fail@example.com", "Subject", "Body");
        assertThat(result).isFalse();
    }

    @Test
    void send_failureContainsFailAnywhere() {
        boolean result = sender.send("test-fail-user@example.com", "Subject", "Body");
        assertThat(result).isFalse();
    }

    @Test
    void send_nullRecipient() {
        boolean result = sender.send(null, "Subject", "Body");
        assertThat(result).isTrue();
    }
}
