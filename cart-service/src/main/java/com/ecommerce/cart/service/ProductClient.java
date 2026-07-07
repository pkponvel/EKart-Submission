package com.ecommerce.cart.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;

/**
 * Client for Product Catalog Service to validate product details.
 */
@Service
public class ProductClient {

    private static final Logger log = LoggerFactory.getLogger(ProductClient.class);

    private final RestClient restClient;

    public ProductClient(@Value("${app.product-service.base-url}") String baseUrl) {
        this.restClient = RestClient.builder().baseUrl(baseUrl).build();
    }

    public ProductInfo getProduct(String productId) {
        try {
            return restClient.get()
                    .uri("/api/v1/products/{productId}", productId)
                    .retrieve()
                    .body(ProductInfo.class);
        } catch (Exception e) {
            log.error("Failed to fetch product {}: {}", productId, e.getMessage());
            return null;
        }
    }

    public record ProductInfo(
        String id,
        String sku,
        String name,
        String slug,
        String status,
        BigDecimal price,
        String currency,
        int availableQuantity,
        String imageUrl
    ) {}
}
