package com.ecommerce.order.service;

import com.ecommerce.order.domain.entity.*;
import com.ecommerce.order.domain.enumtype.AddressSnapshotType;
import com.ecommerce.order.domain.enumtype.OrderStatus;
import com.ecommerce.order.dto.request.CheckoutRequest;
import com.ecommerce.order.dto.response.OrderResponse;
import com.ecommerce.order.exception.OrderOperationException;
import com.ecommerce.order.mapper.OrderMapper;
import com.ecommerce.order.repository.OrderRepository;
import com.ecommerce.order.repository.OutboxEventRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

@Service
public class CheckoutService {

    private final CartClient cartClient;
    private final OrderRepository orderRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final OrderMapper orderMapper;

    public CheckoutService(CartClient cartClient,
                           OrderRepository orderRepository,
                           OutboxEventRepository outboxEventRepository,
                           OrderMapper orderMapper) {
        this.cartClient = cartClient;
        this.orderRepository = orderRepository;
        this.outboxEventRepository = outboxEventRepository;
        this.orderMapper = orderMapper;
    }

    @Transactional
    public OrderResponse checkout(String userId, CheckoutRequest request) {
        // Idempotency check
        if (request.idempotencyKey() != null) {
            var existing = orderRepository.findByIdempotencyKey(request.idempotencyKey());
            if (existing.isPresent()) {
                return orderMapper.toOrderResponse(existing.get());
            }
        }

        // Get cart snapshot (marks cart as CHECKED_OUT)
        CartClient.CartSnapshot snapshot = cartClient.getCartSnapshot(userId);
        if (snapshot.items() == null || snapshot.items().isEmpty()) {
            throw new OrderOperationException("Cart is empty");
        }

        // Generate order number
        String orderNumber = "ORD-" + System.currentTimeMillis();

        // Build order
        Order order = Order.builder()
                .orderNumber(orderNumber)
                .userId(userId)
                .status(OrderStatus.PENDING_PAYMENT)
                .subtotal(snapshot.subtotal())
                .taxAmount(BigDecimal.ZERO)
                .shippingAmount(BigDecimal.ZERO)
                .discountAmount(BigDecimal.ZERO)
                .totalAmount(snapshot.subtotal())
                .currency(snapshot.currency() != null ? snapshot.currency() : "INR")
                .idempotencyKey(request.idempotencyKey())
                .build();
        orderRepository.save(order);

        // Add order items from snapshot
        for (CartClient.CartItemSnapshot item : snapshot.items()) {
            OrderItem orderItem = OrderItem.builder()
                    .order(order)
                    .productId(item.productId())
                    .sku(item.sku())
                    .productName(item.productName())
                    .imageUrl(item.imageUrl())
                    .unitPrice(item.unitPrice())
                    .quantity(item.quantity())
                    .lineTotal(item.lineTotal())
                    .build();
            order.getItems().add(orderItem);
        }

        // Add shipping address snapshot
        addAddressSnapshot(order, request.shippingAddress(), AddressSnapshotType.SHIPPING);

        // Add billing address snapshot (or use shipping if not provided)
        if (request.billingAddress() != null) {
            addAddressSnapshot(order, request.billingAddress(), AddressSnapshotType.BILLING);
        }

        // Add initial status history
        OrderStatusHistory history = OrderStatusHistory.builder()
                .order(order)
                .oldStatus(null)
                .newStatus(OrderStatus.PENDING_PAYMENT)
                .reason("Order created via checkout")
                .build();
        order.getStatusHistory().add(history);

        orderRepository.save(order);

        // Publish order created event
        publishOutboxEvent("Order", order.getId(), "ORDER_CREATED",
                "{\"orderId\":\"" + order.getId() + "\",\"orderNumber\":\"" + orderNumber +
                "\",\"userId\":\"" + userId + "\",\"totalAmount\":" + order.getTotalAmount() +
                ",\"currency\":\"" + order.getCurrency() + "\"}");

        return orderMapper.toOrderResponse(order);
    }

    private void addAddressSnapshot(Order order, CheckoutRequest.AddressSnapshot addr, AddressSnapshotType type) {
        OrderAddressSnapshot snapshot = OrderAddressSnapshot.builder()
                .order(order)
                .type(type)
                .recipientName(addr.recipientName())
                .phoneNumber(addr.phoneNumber())
                .line1(addr.line1())
                .line2(addr.line2())
                .city(addr.city())
                .state(addr.state())
                .postalCode(addr.postalCode())
                .country(addr.country())
                .build();
        order.getAddressSnapshots().add(snapshot);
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
