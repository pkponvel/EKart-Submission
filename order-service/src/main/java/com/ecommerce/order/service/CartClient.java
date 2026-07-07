package com.ecommerce.order.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Service
public class CartClient {

    private static final Logger log = LoggerFactory.getLogger(CartClient.class);
    private final RestClient restClient;

    public CartClient(@Value("${app.cart-service.base-url}") String baseUrl) {
        this.restClient = RestClient.builder().baseUrl(baseUrl).build();
    }

    public CartSnapshot getCartSnapshot(String userId) {
        try {
            return restClient.post()
                    .uri("/api/v1/cart/snapshot")
                    .header("X-User-Id", userId)
                    .retrieve()
                    .body(CartSnapshot.class);
        } catch (Exception e) {
            log.error("Failed to get cart snapshot for user {}: {}", userId, e.getMessage());
            throw new RuntimeException("Failed to retrieve cart snapshot", e);
        }
    }

    public record CartSnapshot(
        String cartId,
        String userId,
        List<CartItemSnapshot> items,
        BigDecimal subtotal,
        String currency,
        Instant snapshotAt
    ) {}

    public record CartItemSnapshot(
        String productId,
        String sku,
        String productName,
        String imageUrl,
        BigDecimal unitPrice,
        String currency,
        int quantity,
        BigDecimal lineTotal
    ) {}
}
