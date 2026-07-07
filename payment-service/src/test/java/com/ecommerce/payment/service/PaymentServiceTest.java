package com.ecommerce.payment.service;

import com.ecommerce.payment.domain.entity.*;
import com.ecommerce.payment.domain.enumtype.*;
import com.ecommerce.payment.dto.request.InitiatePaymentRequest;
import com.ecommerce.payment.dto.request.RefundRequest;
import com.ecommerce.payment.dto.response.PaymentResponse;
import com.ecommerce.payment.exception.PaymentOperationException;
import com.ecommerce.payment.exception.ResourceNotFoundException;
import com.ecommerce.payment.repository.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    @Mock private PaymentRepository paymentRepository;
    @Mock private PaymentAttemptRepository paymentAttemptRepository;
    @Mock private PaymentTransactionRepository paymentTransactionRepository;
    @Mock private ReceiptRepository receiptRepository;
    @Mock private RefundRepository refundRepository;
    @Mock private OutboxEventRepository outboxEventRepository;
    @Mock private PaymentProviderClient providerClient;

    @InjectMocks private PaymentService paymentService;

    private Payment buildPayment(PaymentStatus status) {
        Payment payment = Payment.builder()
                .orderId("order-123")
                .userId("user-456")
                .amount(new BigDecimal("100.00"))
                .currency("INR")
                .status(status)
                .paymentMethodType(PaymentMethodType.CARD)
                .provider(PaymentProvider.MOCK)
                .build();
        payment.setId("pay-001");
        payment.setCreatedAt(Instant.now());
        payment.setUpdatedAt(Instant.now());
        payment.setAttempts(new ArrayList<>());
        return payment;
    }

    @Test
    void initiatePayment_success() {
        InitiatePaymentRequest request = new InitiatePaymentRequest(
                "order-123", new BigDecimal("100.00"), "INR", "CARD", "MOCK");

        when(paymentRepository.save(any(Payment.class))).thenAnswer(inv -> {
            Payment p = inv.getArgument(0);
            p.setId("pay-001");
            p.setCreatedAt(Instant.now());
            return p;
        });

        PaymentResponse response = paymentService.initiatePayment("user-456", request);

        assertThat(response.status()).isEqualTo("INITIATED");
        assertThat(response.orderId()).isEqualTo("order-123");
        verify(paymentRepository).save(any(Payment.class));
        verify(outboxEventRepository).save(argThat(e -> e.getEventType().equals("PAYMENT_INITIATED")));
    }

    @Test
    void confirmPayment_success() {
        Payment payment = buildPayment(PaymentStatus.INITIATED);
        when(paymentRepository.findById("pay-001")).thenReturn(Optional.of(payment));
        when(providerClient.charge(any(), any(), any(), any()))
                .thenReturn(new PaymentProviderClient.ProviderResponse(
                        true, "txn-001", "pp-001", null, "{\"status\":\"captured\"}"));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));

        PaymentResponse response = paymentService.confirmPayment("pay-001");

        assertThat(response.status()).isEqualTo("SUCCEEDED");
        verify(receiptRepository).save(any(Receipt.class));
        verify(paymentTransactionRepository).save(any(PaymentTransaction.class));
        verify(outboxEventRepository).save(argThat(e -> e.getEventType().equals("PAYMENT_SUCCEEDED")));
    }

    @Test
    void confirmPayment_providerFails() {
        Payment payment = buildPayment(PaymentStatus.INITIATED);
        when(paymentRepository.findById("pay-001")).thenReturn(Optional.of(payment));
        when(providerClient.charge(any(), any(), any(), any()))
                .thenReturn(new PaymentProviderClient.ProviderResponse(
                        false, null, null, "Insufficient funds", "{\"error\":\"insufficient_funds\"}"));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));

        PaymentResponse response = paymentService.confirmPayment("pay-001");

        assertThat(response.status()).isEqualTo("FAILED");
        verify(receiptRepository, never()).save(any());
        verify(outboxEventRepository).save(argThat(e -> e.getEventType().equals("PAYMENT_FAILED")));
    }

    @Test
    void confirmPayment_invalidStatus() {
        Payment payment = buildPayment(PaymentStatus.SUCCEEDED);
        when(paymentRepository.findById("pay-001")).thenReturn(Optional.of(payment));

        assertThatThrownBy(() -> paymentService.confirmPayment("pay-001"))
                .isInstanceOf(PaymentOperationException.class)
                .hasMessageContaining("cannot be confirmed");
    }

    @Test
    void confirmPayment_notFound() {
        when(paymentRepository.findById("nonexistent")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> paymentService.confirmPayment("nonexistent"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void getPayment_success() {
        Payment payment = buildPayment(PaymentStatus.SUCCEEDED);
        when(paymentRepository.findById("pay-001")).thenReturn(Optional.of(payment));

        PaymentResponse response = paymentService.getPayment("pay-001");

        assertThat(response.id()).isEqualTo("pay-001");
        assertThat(response.status()).isEqualTo("SUCCEEDED");
    }

    @Test
    void getPayment_notFound() {
        when(paymentRepository.findById("nonexistent")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> paymentService.getPayment("nonexistent"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void initiateRefund_success() {
        Payment payment = buildPayment(PaymentStatus.SUCCEEDED);
        payment.setProviderPaymentId("pp-001");
        when(paymentRepository.findById("pay-001")).thenReturn(Optional.of(payment));
        when(providerClient.refund("pp-001", new BigDecimal("50.00")))
                .thenReturn(new PaymentProviderClient.ProviderResponse(
                        true, "refund-txn-001", "pp-001", null, "{\"status\":\"refunded\"}"));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));

        RefundRequest request = new RefundRequest(new BigDecimal("50.00"), "Customer request");
        PaymentResponse response = paymentService.initiateRefund("pay-001", request);

        assertThat(response.status()).isEqualTo("REFUNDED");
        verify(refundRepository).save(any(Refund.class));
        verify(outboxEventRepository).save(argThat(e -> e.getEventType().equals("PAYMENT_REFUNDED")));
    }

    @Test
    void initiateRefund_notSucceeded() {
        Payment payment = buildPayment(PaymentStatus.INITIATED);
        when(paymentRepository.findById("pay-001")).thenReturn(Optional.of(payment));

        RefundRequest request = new RefundRequest(new BigDecimal("50.00"), "reason");
        assertThatThrownBy(() -> paymentService.initiateRefund("pay-001", request))
                .isInstanceOf(PaymentOperationException.class)
                .hasMessageContaining("only refund succeeded");
    }

    @Test
    void initiateRefund_exceedsAmount() {
        Payment payment = buildPayment(PaymentStatus.SUCCEEDED);
        when(paymentRepository.findById("pay-001")).thenReturn(Optional.of(payment));

        RefundRequest request = new RefundRequest(new BigDecimal("200.00"), "reason");
        assertThatThrownBy(() -> paymentService.initiateRefund("pay-001", request))
                .isInstanceOf(PaymentOperationException.class)
                .hasMessageContaining("exceeds payment amount");
    }
}
