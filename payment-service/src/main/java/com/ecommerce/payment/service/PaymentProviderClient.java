package com.ecommerce.payment.service;

import java.math.BigDecimal;

/**
 * Abstraction for payment provider integration.
 */
public interface PaymentProviderClient {

    ProviderResponse charge(String paymentId, BigDecimal amount, String currency, String methodType);

    ProviderResponse refund(String providerPaymentId, BigDecimal amount);

    record ProviderResponse(
        boolean success,
        String providerTransactionId,
        String providerPaymentId,
        String failureReason,
        String rawResponse
    ) {}
}
