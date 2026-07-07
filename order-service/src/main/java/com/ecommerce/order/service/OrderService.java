package com.ecommerce.order.service;

import com.ecommerce.order.domain.entity.Order;
import com.ecommerce.order.domain.entity.OrderStatusHistory;
import com.ecommerce.order.domain.entity.OutboxEvent;
import com.ecommerce.order.domain.entity.Shipment;
import com.ecommerce.order.domain.enumtype.OrderStatus;
import com.ecommerce.order.dto.response.OrderResponse;
import com.ecommerce.order.dto.response.OrderSummaryResponse;
import com.ecommerce.order.dto.response.TrackingResponse;
import com.ecommerce.order.exception.OrderOperationException;
import com.ecommerce.order.exception.ResourceNotFoundException;
import com.ecommerce.order.mapper.OrderMapper;
import com.ecommerce.order.repository.OrderRepository;
import com.ecommerce.order.repository.OrderStatusHistoryRepository;
import com.ecommerce.order.repository.OutboxEventRepository;
import com.ecommerce.order.repository.ShipmentRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final OrderStatusHistoryRepository statusHistoryRepository;
    private final ShipmentRepository shipmentRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final OrderMapper orderMapper;

    public OrderService(OrderRepository orderRepository,
                        OrderStatusHistoryRepository statusHistoryRepository,
                        ShipmentRepository shipmentRepository,
                        OutboxEventRepository outboxEventRepository,
                        OrderMapper orderMapper) {
        this.orderRepository = orderRepository;
        this.statusHistoryRepository = statusHistoryRepository;
        this.shipmentRepository = shipmentRepository;
        this.outboxEventRepository = outboxEventRepository;
        this.orderMapper = orderMapper;
    }

    @Transactional(readOnly = true)
    public Page<OrderSummaryResponse> getOrderHistory(String userId, Pageable pageable) {
        return orderRepository.findByUserIdOrderByCreatedAtDesc(userId, pageable)
                .map(orderMapper::toOrderSummaryResponse);
    }

    @Transactional(readOnly = true)
    public OrderResponse getOrder(String userId, String orderId) {
        Order order = orderRepository.findByIdWithDetails(orderId)
                .filter(o -> o.getUserId().equals(userId))
                .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + orderId));
        return orderMapper.toOrderResponse(order);
    }

    @Transactional(readOnly = true)
    public TrackingResponse getTracking(String userId, String orderId) {
        Order order = orderRepository.findByIdAndUserId(orderId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + orderId));

        List<OrderStatusHistory> history = statusHistoryRepository.findByOrderIdOrderByChangedAtDesc(orderId);
        Shipment shipment = shipmentRepository.findByOrderId(orderId).orElse(null);

        TrackingResponse.ShipmentInfo shipmentInfo = shipment != null
                ? new TrackingResponse.ShipmentInfo(shipment.getCarrier(), shipment.getTrackingNumber(),
                    shipment.getStatus().name(), shipment.getShippedAt(), shipment.getDeliveredAt())
                : null;

        List<TrackingResponse.StatusHistoryEntry> historyEntries = history.stream()
                .map(h -> new TrackingResponse.StatusHistoryEntry(
                        h.getOldStatus() != null ? h.getOldStatus().name() : null,
                        h.getNewStatus().name(),
                        h.getReason(),
                        h.getChangedAt()
                ))
                .toList();

        return new TrackingResponse(order.getId(), order.getOrderNumber(),
                order.getStatus().name(), shipmentInfo, historyEntries);
    }

    @Transactional
    public OrderResponse cancelOrder(String userId, String orderId) {
        Order order = orderRepository.findByIdAndUserId(orderId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + orderId));

        if (order.getStatus() != OrderStatus.PENDING_PAYMENT && order.getStatus() != OrderStatus.CONFIRMED) {
            throw new OrderOperationException("Cannot cancel order in status: " + order.getStatus());
        }

        OrderStatus oldStatus = order.getStatus();
        order.setStatus(OrderStatus.CANCELLED);
        orderRepository.save(order);

        OrderStatusHistory history = OrderStatusHistory.builder()
                .order(order)
                .oldStatus(oldStatus)
                .newStatus(OrderStatus.CANCELLED)
                .reason("Cancelled by user")
                .build();
        statusHistoryRepository.save(history);

        publishOutboxEvent("Order", order.getId(), "ORDER_CANCELLED",
                "{\"orderId\":\"" + order.getId() + "\",\"userId\":\"" + userId + "\"}");

        return orderMapper.toOrderResponse(order);
    }

    @Transactional
    public void handlePaymentSucceeded(String orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + orderId));

        if (order.getStatus() != OrderStatus.PENDING_PAYMENT) return;

        OrderStatus oldStatus = order.getStatus();
        order.setStatus(OrderStatus.CONFIRMED);
        orderRepository.save(order);

        statusHistoryRepository.save(OrderStatusHistory.builder()
                .order(order).oldStatus(oldStatus).newStatus(OrderStatus.CONFIRMED)
                .reason("Payment succeeded").build());

        publishOutboxEvent("Order", order.getId(), "ORDER_CONFIRMED",
                "{\"orderId\":\"" + order.getId() + "\",\"userId\":\"" + order.getUserId() + "\"}");
    }

    @Transactional
    public void handlePaymentFailed(String orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + orderId));

        if (order.getStatus() != OrderStatus.PENDING_PAYMENT) return;

        OrderStatus oldStatus = order.getStatus();
        order.setStatus(OrderStatus.PAYMENT_FAILED);
        orderRepository.save(order);

        statusHistoryRepository.save(OrderStatusHistory.builder()
                .order(order).oldStatus(oldStatus).newStatus(OrderStatus.PAYMENT_FAILED)
                .reason("Payment failed").build());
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
