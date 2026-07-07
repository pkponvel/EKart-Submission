package com.ecommerce.order.service;

import com.ecommerce.order.domain.entity.Order;
import com.ecommerce.order.domain.entity.OutboxEvent;
import com.ecommerce.order.domain.enumtype.OrderStatus;
import com.ecommerce.order.dto.request.CheckoutRequest;
import com.ecommerce.order.dto.response.OrderResponse;
import com.ecommerce.order.exception.OrderOperationException;
import com.ecommerce.order.mapper.OrderMapper;
import com.ecommerce.order.repository.OrderRepository;
import com.ecommerce.order.repository.OutboxEventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CheckoutServiceTest {

    @Mock private CartClient cartClient;
    @Mock private OrderRepository orderRepository;
    @Mock private OutboxEventRepository outboxEventRepository;

    private CheckoutService checkoutService;

    @BeforeEach
    void setUp() {
        OrderMapper orderMapper = new OrderMapper();
        checkoutService = new CheckoutService(cartClient, orderRepository, outboxEventRepository, orderMapper);
    }

    @Test
    void checkout_shouldCreateOrder_whenCartHasItems() {
        String userId = "user-1";
        CheckoutRequest.AddressSnapshot addr = new CheckoutRequest.AddressSnapshot(
                "John Doe", "9876543210", "123 Main St", null, "Mumbai", "MH", "400001", "India");
        CheckoutRequest request = new CheckoutRequest(addr, null, "idem-key-1");

        CartClient.CartSnapshot snapshot = new CartClient.CartSnapshot(
                "cart-1", userId,
                List.of(new CartClient.CartItemSnapshot("prod-1", "SKU-001", "Product 1",
                        "http://img.com/1.jpg", new BigDecimal("499.99"), "INR", 2, new BigDecimal("999.98"))),
                new BigDecimal("999.98"), "INR", Instant.now()
        );

        when(orderRepository.findByIdempotencyKey("idem-key-1")).thenReturn(Optional.empty());
        when(cartClient.getCartSnapshot(userId)).thenReturn(snapshot);
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> {
            Order o = inv.getArgument(0);
            if (o.getId() == null) { o.setId("order-1"); o.setCreatedAt(Instant.now()); o.setUpdatedAt(Instant.now()); }
            return o;
        });
        when(outboxEventRepository.save(any(OutboxEvent.class))).thenAnswer(inv -> inv.getArgument(0));

        OrderResponse response = checkoutService.checkout(userId, request);

        assertThat(response.status()).isEqualTo("PENDING_PAYMENT");
        assertThat(response.totalAmount()).isEqualByComparingTo("999.98");
        assertThat(response.items()).hasSize(1);
        verify(orderRepository, atLeastOnce()).save(any(Order.class));
        verify(outboxEventRepository).save(any(OutboxEvent.class));
    }

    @Test
    void checkout_shouldThrow_whenCartIsEmpty() {
        String userId = "user-1";
        CheckoutRequest.AddressSnapshot addr = new CheckoutRequest.AddressSnapshot(
                "John", null, "Line1", null, "City", null, "12345", "IN");
        CheckoutRequest request = new CheckoutRequest(addr, null, null);

        CartClient.CartSnapshot snapshot = new CartClient.CartSnapshot(
                "cart-1", userId, List.of(), BigDecimal.ZERO, "INR", Instant.now());

        when(cartClient.getCartSnapshot(userId)).thenReturn(snapshot);

        assertThatThrownBy(() -> checkoutService.checkout(userId, request))
                .isInstanceOf(OrderOperationException.class)
                .hasMessageContaining("Cart is empty");
    }

    @Test
    void checkout_shouldReturnExisting_whenIdempotencyKeyMatches() {
        String userId = "user-1";
        CheckoutRequest.AddressSnapshot addr = new CheckoutRequest.AddressSnapshot(
                "John", null, "Line1", null, "City", null, "12345", "IN");
        CheckoutRequest request = new CheckoutRequest(addr, null, "existing-key");

        Order existingOrder = Order.builder()
                .id("order-existing").orderNumber("ORD-123").userId(userId)
                .status(OrderStatus.PENDING_PAYMENT).subtotal(BigDecimal.TEN)
                .taxAmount(BigDecimal.ZERO).shippingAmount(BigDecimal.ZERO)
                .discountAmount(BigDecimal.ZERO).totalAmount(BigDecimal.TEN)
                .currency("INR").idempotencyKey("existing-key")
                .createdAt(Instant.now()).updatedAt(Instant.now())
                .build();

        when(orderRepository.findByIdempotencyKey("existing-key")).thenReturn(Optional.of(existingOrder));

        OrderResponse response = checkoutService.checkout(userId, request);

        assertThat(response.id()).isEqualTo("order-existing");
        verify(cartClient, never()).getCartSnapshot(any());
    }

    @Test
    void checkout_shouldThrow_whenCartItemsNull() {
        String userId = "user-1";
        CheckoutRequest.AddressSnapshot addr = new CheckoutRequest.AddressSnapshot(
                "John", null, "Line1", null, "City", null, "12345", "IN");
        CheckoutRequest request = new CheckoutRequest(addr, null, null);

        CartClient.CartSnapshot snapshot = new CartClient.CartSnapshot(
                "cart-1", userId, null, BigDecimal.ZERO, "INR", Instant.now());

        when(cartClient.getCartSnapshot(userId)).thenReturn(snapshot);

        assertThatThrownBy(() -> checkoutService.checkout(userId, request))
                .isInstanceOf(OrderOperationException.class)
                .hasMessageContaining("Cart is empty");
    }

    @Test
    void checkout_shouldSetCorrectOrderFields() {
        String userId = "user-2";
        CheckoutRequest.AddressSnapshot addr = new CheckoutRequest.AddressSnapshot(
                "Jane Doe", "1234567890", "456 Oak Ave", "Apt 2", "Delhi", "DL", "110001", "India");
        CheckoutRequest request = new CheckoutRequest(addr, null, "new-idem-key");

        CartClient.CartSnapshot snapshot = new CartClient.CartSnapshot(
                "cart-2", userId,
                List.of(new CartClient.CartItemSnapshot("prod-2", "SKU-002", "Product 2",
                        "http://img.com/2.jpg", new BigDecimal("250.00"), "INR", 1, new BigDecimal("250.00"))),
                new BigDecimal("250.00"), "INR", Instant.now()
        );

        when(orderRepository.findByIdempotencyKey("new-idem-key")).thenReturn(Optional.empty());
        when(cartClient.getCartSnapshot(userId)).thenReturn(snapshot);
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> {
            Order o = inv.getArgument(0);
            if (o.getId() == null) { o.setId("order-2"); o.setCreatedAt(Instant.now()); o.setUpdatedAt(Instant.now()); }
            return o;
        });
        when(outboxEventRepository.save(any(OutboxEvent.class))).thenAnswer(inv -> inv.getArgument(0));

        OrderResponse response = checkoutService.checkout(userId, request);

        assertThat(response.status()).isEqualTo("PENDING_PAYMENT");
        assertThat(response.totalAmount()).isEqualByComparingTo("250.00");
        assertThat(response.items()).hasSize(1);
        verify(outboxEventRepository).save(any(OutboxEvent.class));
    }
}
