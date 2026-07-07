package com.ecommerce.payment.controller;

import com.ecommerce.payment.dto.response.PaymentResponse;
import com.ecommerce.payment.exception.GlobalExceptionHandler;
import com.ecommerce.payment.service.PaymentService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(PaymentController.class)
class PaymentControllerTest {

    @Autowired private MockMvc mockMvc;
    @MockBean private PaymentService paymentService;

    private PaymentResponse sampleResponse() {
        return new PaymentResponse(
                "pay-001", "order-123", "user-456",
                new BigDecimal("100.00"), "INR", "INITIATED",
                "CARD", "MOCK", null, null, Instant.now());
    }

    @Test
    void initiate_returns201() throws Exception {
        when(paymentService.initiatePayment(eq("user-456"), any())).thenReturn(sampleResponse());

        mockMvc.perform(post("/api/v1/payments")
                        .header("X-User-Id", "user-456")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {"orderId":"order-123","amount":100.00,"currency":"INR","paymentMethodType":"CARD","provider":"MOCK"}
                            """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("pay-001"))
                .andExpect(jsonPath("$.status").value("INITIATED"));
    }

    @Test
    void confirm_returns200() throws Exception {
        PaymentResponse confirmed = new PaymentResponse(
                "pay-001", "order-123", "user-456",
                new BigDecimal("100.00"), "INR", "SUCCEEDED",
                "CARD", "MOCK", "pp-001", "RCP-123", Instant.now());
        when(paymentService.confirmPayment("pay-001")).thenReturn(confirmed);

        mockMvc.perform(post("/api/v1/payments/pay-001/confirm"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCEEDED"));
    }

    @Test
    void get_returns200() throws Exception {
        when(paymentService.getPayment("pay-001")).thenReturn(sampleResponse());

        mockMvc.perform(get("/api/v1/payments/pay-001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("pay-001"));
    }

    @Test
    void refund_returns200() throws Exception {
        PaymentResponse refunded = new PaymentResponse(
                "pay-001", "order-123", "user-456",
                new BigDecimal("100.00"), "INR", "REFUNDED",
                "CARD", "MOCK", "pp-001", "RCP-123", Instant.now());
        when(paymentService.initiateRefund(eq("pay-001"), any())).thenReturn(refunded);

        mockMvc.perform(post("/api/v1/payments/pay-001/refund")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {"amount":50.00,"reason":"Customer request"}
                            """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REFUNDED"));
    }

    @Test
    void initiate_missingHeader_returnsError() throws Exception {
        mockMvc.perform(post("/api/v1/payments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {"orderId":"order-123","amount":100.00,"currency":"INR","paymentMethodType":"CARD","provider":"MOCK"}
                            """))
                .andExpect(status().is5xxServerError());
    }
}
