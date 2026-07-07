package com.ecommerce.order.mapper;

import com.ecommerce.order.domain.entity.Order;
import com.ecommerce.order.domain.entity.OrderAddressSnapshot;
import com.ecommerce.order.domain.entity.OrderItem;
import com.ecommerce.order.dto.response.OrderResponse;
import com.ecommerce.order.dto.response.OrderSummaryResponse;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;

@Component
public class OrderMapper {

    public OrderResponse toOrderResponse(Order order) {
        List<OrderResponse.OrderItemResponse> items = order.getItems() != null
                ? order.getItems().stream().map(this::toItemResponse).toList()
                : Collections.emptyList();

        List<OrderResponse.AddressSnapshotResponse> addresses = order.getAddressSnapshots() != null
                ? order.getAddressSnapshots().stream().map(this::toAddressResponse).toList()
                : Collections.emptyList();

        return new OrderResponse(
                order.getId(),
                order.getOrderNumber(),
                order.getStatus().name(),
                order.getSubtotal(),
                order.getTaxAmount(),
                order.getShippingAmount(),
                order.getDiscountAmount(),
                order.getTotalAmount(),
                order.getCurrency(),
                items,
                addresses,
                order.getCreatedAt()
        );
    }

    public OrderSummaryResponse toOrderSummaryResponse(Order order) {
        int itemCount = order.getItems() != null ? order.getItems().size() : 0;
        return new OrderSummaryResponse(
                order.getId(),
                order.getOrderNumber(),
                order.getStatus().name(),
                order.getTotalAmount(),
                order.getCurrency(),
                itemCount,
                order.getCreatedAt()
        );
    }

    private OrderResponse.OrderItemResponse toItemResponse(OrderItem item) {
        return new OrderResponse.OrderItemResponse(
                item.getId(), item.getProductId(), item.getSku(),
                item.getProductName(), item.getImageUrl(),
                item.getUnitPrice(), item.getQuantity(), item.getLineTotal()
        );
    }

    private OrderResponse.AddressSnapshotResponse toAddressResponse(OrderAddressSnapshot addr) {
        return new OrderResponse.AddressSnapshotResponse(
                addr.getType().name(), addr.getRecipientName(), addr.getPhoneNumber(),
                addr.getLine1(), addr.getLine2(), addr.getCity(),
                addr.getState(), addr.getPostalCode(), addr.getCountry()
        );
    }
}
