package com.ecommerce.payment.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class MockPaymentProviderClientTest {

    private final MockPaymentProviderClient client = new MockPaymentProviderClient();

    @Test
    void charge_success() {
        PaymentProviderClient.ProviderResponse response =
                client.charge("pay-001", new BigDecimal("100.00"), "INR", "CARD");

        assertThat(response.success()).isTrue();
        assertThat(response.providerTransactionId()).startsWith("mock_txn_");
        assertThat(response.providerPaymentId()).startsWith("mock_pay_");
        assertThat(response.failureReason()).isNull();
    }

    @Test
    void charge_failure() {
        PaymentProviderClient.ProviderResponse response =
                client.charge("pay-002", new BigDecimal("99.99"), "INR", "CARD");

        assertThat(response.success()).isFalse();
        assertThat(response.failureReason()).contains("Insufficient funds");
        assertThat(response.providerTransactionId()).isNull();
    }

    @Test
    void refund_success() {
        PaymentProviderClient.ProviderResponse response =
                client.refund("pp-001", new BigDecimal("50.00"));

        assertThat(response.success()).isTrue();
        assertThat(response.providerTransactionId()).startsWith("mock_refund_");
    }
}
