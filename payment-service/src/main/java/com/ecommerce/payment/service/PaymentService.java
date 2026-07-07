package com.ecommerce.payment.service;

import com.ecommerce.payment.domain.entity.*;
import com.ecommerce.payment.domain.enumtype.*;
import com.ecommerce.payment.dto.request.InitiatePaymentRequest;
import com.ecommerce.payment.dto.request.RefundRequest;
import com.ecommerce.payment.dto.response.PaymentResponse;
import com.ecommerce.payment.exception.PaymentOperationException;
import com.ecommerce.payment.exception.ResourceNotFoundException;
import com.ecommerce.payment.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final PaymentAttemptRepository paymentAttemptRepository;
    private final PaymentTransactionRepository paymentTransactionRepository;
    private final ReceiptRepository receiptRepository;
    private final RefundRepository refundRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final PaymentProviderClient providerClient;

    public PaymentService(PaymentRepository paymentRepository,
                          PaymentAttemptRepository paymentAttemptRepository,
                          PaymentTransactionRepository paymentTransactionRepository,
                          ReceiptRepository receiptRepository,
                          RefundRepository refundRepository,
                          OutboxEventRepository outboxEventRepository,
                          PaymentProviderClient providerClient) {
        this.paymentRepository = paymentRepository;
        this.paymentAttemptRepository = paymentAttemptRepository;
        this.paymentTransactionRepository = paymentTransactionRepository;
        this.receiptRepository = receiptRepository;
        this.refundRepository = refundRepository;
        this.outboxEventRepository = outboxEventRepository;
        this.providerClient = providerClient;
    }

    @Transactional
    public PaymentResponse initiatePayment(String userId, InitiatePaymentRequest request) {
        PaymentMethodType methodType = PaymentMethodType.valueOf(request.paymentMethodType());
        PaymentProvider provider = request.provider() != null
                ? PaymentProvider.valueOf(request.provider()) : PaymentProvider.MOCK;
        String currency = request.currency() != null ? request.currency() : "INR";

        Payment payment = Payment.builder()
                .orderId(request.orderId())
                .userId(userId)
                .amount(request.amount())
                .currency(currency)
                .status(PaymentStatus.INITIATED)
                .paymentMethodType(methodType)
                .provider(provider)
                .build();
        paymentRepository.save(payment);

        publishOutboxEvent("Payment", payment.getId(), "PAYMENT_INITIATED",
                "{\"paymentId\":\"" + payment.getId() + "\",\"orderId\":\"" + payment.getOrderId() +
                "\",\"amount\":" + payment.getAmount() + ",\"currency\":\"" + currency + "\"}");

        return toResponse(payment);
    }

    @Transactional
    public PaymentResponse confirmPayment(String paymentId) {
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found: " + paymentId));

        if (payment.getStatus() != PaymentStatus.INITIATED && payment.getStatus() != PaymentStatus.PENDING) {
            throw new PaymentOperationException("Payment cannot be confirmed in status: " + payment.getStatus());
        }

        int attemptNumber = payment.getAttempts().size() + 1;

        // Call provider
        PaymentProviderClient.ProviderResponse result = providerClient.charge(
                payment.getId(), payment.getAmount(), payment.getCurrency(),
                payment.getPaymentMethodType().name());

        // Record attempt
        PaymentAttempt attempt = PaymentAttempt.builder()
                .payment(payment)
                .attemptNumber(attemptNumber)
                .status(result.success() ? PaymentStatus.SUCCEEDED : PaymentStatus.FAILED)
                .providerResponse(result.rawResponse())
                .failureReason(result.failureReason())
                .build();
        paymentAttemptRepository.save(attempt);

        if (result.success()) {
            payment.setStatus(PaymentStatus.SUCCEEDED);
            payment.setProviderPaymentId(result.providerPaymentId());

            // Record transaction
            PaymentTransaction txn = PaymentTransaction.builder()
                    .payment(payment)
                    .providerTransactionId(result.providerTransactionId())
                    .transactionType("CHARGE")
                    .amount(payment.getAmount())
                    .status("SUCCEEDED")
                    .rawResponse(result.rawResponse())
                    .build();
            paymentTransactionRepository.save(txn);

            // Generate receipt
            Receipt receipt = Receipt.builder()
                    .payment(payment)
                    .receiptNumber("RCP-" + System.currentTimeMillis())
                    .build();
            receiptRepository.save(receipt);
            payment.setReceipt(receipt);

            publishOutboxEvent("Payment", payment.getOrderId(), "PAYMENT_SUCCEEDED",
                    "{\"paymentId\":\"" + payment.getId() + "\",\"orderId\":\"" + payment.getOrderId() +
                    "\",\"amount\":" + payment.getAmount() + "}");
        } else {
            payment.setStatus(PaymentStatus.FAILED);

            publishOutboxEvent("Payment", payment.getOrderId(), "PAYMENT_FAILED",
                    "{\"paymentId\":\"" + payment.getId() + "\",\"orderId\":\"" + payment.getOrderId() +
                    "\",\"reason\":\"" + result.failureReason() + "\"}");
        }

        paymentRepository.save(payment);
        return toResponse(payment);
    }

    @Transactional
    public PaymentResponse failPayment(String paymentId) {
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found: " + paymentId));

        payment.setStatus(PaymentStatus.FAILED);
        paymentRepository.save(payment);

        publishOutboxEvent("Payment", payment.getOrderId(), "PAYMENT_FAILED",
                "{\"paymentId\":\"" + payment.getId() + "\",\"orderId\":\"" + payment.getOrderId() +
                "\",\"reason\":\"Manually failed\"}");

        return toResponse(payment);
    }

    @Transactional(readOnly = true)
    public PaymentResponse getPayment(String paymentId) {
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found: " + paymentId));
        return toResponse(payment);
    }

    @Transactional
    public PaymentResponse initiateRefund(String paymentId, RefundRequest request) {
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found: " + paymentId));

        if (payment.getStatus() != PaymentStatus.SUCCEEDED) {
            throw new PaymentOperationException("Can only refund succeeded payments");
        }

        if (request.amount().compareTo(payment.getAmount()) > 0) {
            throw new PaymentOperationException("Refund amount exceeds payment amount");
        }

        PaymentProviderClient.ProviderResponse result = providerClient.refund(
                payment.getProviderPaymentId(), request.amount());

        Refund refund = Refund.builder()
                .payment(payment)
                .amount(request.amount())
                .status(result.success() ? RefundStatus.SUCCEEDED : RefundStatus.FAILED)
                .reason(request.reason())
                .build();
        refundRepository.save(refund);

        if (result.success()) {
            payment.setStatus(PaymentStatus.REFUNDED);
            paymentRepository.save(payment);

            publishOutboxEvent("Payment", payment.getOrderId(), "PAYMENT_REFUNDED",
                    "{\"paymentId\":\"" + payment.getId() + "\",\"orderId\":\"" + payment.getOrderId() +
                    "\",\"refundAmount\":" + request.amount() + "}");
        }

        return toResponse(payment);
    }

    private PaymentResponse toResponse(Payment payment) {
        String receiptNumber = payment.getReceipt() != null ? payment.getReceipt().getReceiptNumber() : null;
        return new PaymentResponse(
                payment.getId(), payment.getOrderId(), payment.getUserId(),
                payment.getAmount(), payment.getCurrency(), payment.getStatus().name(),
                payment.getPaymentMethodType().name(), payment.getProvider().name(),
                payment.getProviderPaymentId(), receiptNumber, payment.getCreatedAt()
        );
    }

    private void publishOutboxEvent(String aggregateType, String aggregateId, String eventType, String payload) {
        OutboxEvent event = OutboxEvent.builder()
                .aggregateType(aggregateType)
                .aggregateId(aggregateId)
                .eventType(eventType)
                .payload(payload)
                .build();
        outboxEventRepository.save(event);
    }
}
