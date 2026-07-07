package com.ecommerce.cart.mapper;

import com.ecommerce.cart.domain.document.Cart;
import com.ecommerce.cart.domain.document.CartItem;
import com.ecommerce.cart.dto.response.CartResponse;
import com.ecommerce.cart.dto.response.CartSnapshotResponse;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Component
public class CartMapper {

    public CartResponse toCartResponse(Cart cart) {
        List<CartResponse.CartItemResponse> itemResponses = cart.getItems().stream()
                .map(this::toCartItemResponse)
                .toList();

        BigDecimal subtotal = cart.getItems().stream()
                .map(item -> item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        String currency = cart.getItems().isEmpty() ? "INR" : cart.getItems().get(0).getCurrency();
        int totalItems = cart.getItems().stream().mapToInt(CartItem::getQuantity).sum();

        return new CartResponse(
                cart.getId(),
                cart.getUserId(),
                cart.getStatus().name(),
                itemResponses,
                subtotal,
                currency,
                totalItems,
                cart.getUpdatedAt()
        );
    }

    public CartSnapshotResponse toCartSnapshotResponse(Cart cart) {
        List<CartSnapshotResponse.CartItemSnapshot> snapshots = cart.getItems().stream()
                .map(item -> new CartSnapshotResponse.CartItemSnapshot(
                        item.getProductId(),
                        item.getSku(),
                        item.getProductName(),
                        item.getImageUrl(),
                        item.getUnitPrice(),
                        item.getCurrency(),
                        item.getQuantity(),
                        item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity()))
                ))
                .toList();

        BigDecimal subtotal = snapshots.stream()
                .map(CartSnapshotResponse.CartItemSnapshot::lineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        String currency = cart.getItems().isEmpty() ? "INR" : cart.getItems().get(0).getCurrency();

        return new CartSnapshotResponse(
                cart.getId(),
                cart.getUserId(),
                snapshots,
                subtotal,
                currency,
                Instant.now()
        );
    }

    private CartResponse.CartItemResponse toCartItemResponse(CartItem item) {
        BigDecimal lineTotal = item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity()));
        return new CartResponse.CartItemResponse(
                item.getId(),
                item.getProductId(),
                item.getSku(),
                item.getProductName(),
                item.getImageUrl(),
                item.getUnitPrice(),
                item.getCurrency(),
                item.getQuantity(),
                lineTotal,
                item.getAddedAt()
        );
    }
}
