package com.ecommerce.payment.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Mock payment provider for local development.
 * Always succeeds unless amount ends in .99 (simulates failure).
 */
@Component
public class MockPaymentProviderClient implements PaymentProviderClient {

    private static final Logger log = LoggerFactory.getLogger(MockPaymentProviderClient.class);

    @Override
    public ProviderResponse charge(String paymentId, BigDecimal amount, String currency, String methodType) {
        log.info("MOCK: Charging {} {} for payment {} via {}", amount, currency, paymentId, methodType);

        // Simulate failure for amounts ending in .99
        if (amount.remainder(BigDecimal.ONE).compareTo(new BigDecimal("0.99")) == 0) {
            return new ProviderResponse(false, null, null, "Insufficient funds (mock)", "{\"error\":\"insufficient_funds\"}");
        }

        String txnId = "mock_txn_" + UUID.randomUUID().toString().substring(0, 8);
        String ppId = "mock_pay_" + UUID.randomUUID().toString().substring(0, 8);
        return new ProviderResponse(true, txnId, ppId, null, "{\"status\":\"captured\",\"id\":\"" + ppId + "\"}");
    }

    @Override
    public ProviderResponse refund(String providerPaymentId, BigDecimal amount) {
        log.info("MOCK: Refunding {} for provider payment {}", amount, providerPaymentId);
        String txnId = "mock_refund_" + UUID.randomUUID().toString().substring(0, 8);
        return new ProviderResponse(true, txnId, providerPaymentId, null, "{\"status\":\"refunded\"}");
    }
}
