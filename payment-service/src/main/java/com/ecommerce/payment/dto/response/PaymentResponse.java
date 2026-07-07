package com.ecommerce.payment.dto.response;

import java.math.BigDecimal;
import java.time.Instant;

public record PaymentResponse(
    String id,
    String orderId,
    String userId,
    BigDecimal amount,
    String currency,
    String status,
    String paymentMethodType,
    String provider,
    String providerPaymentId,
    String receiptNumber,
    Instant createdAt
) {}
