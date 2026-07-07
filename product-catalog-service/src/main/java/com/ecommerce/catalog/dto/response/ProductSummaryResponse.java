package com.ecommerce.catalog.dto.response;

import java.math.BigDecimal;

public record ProductSummaryResponse(
    String id,
    String sku,
    String name,
    String slug,
    String status,
    String categoryName,
    String brandName,
    BigDecimal price,
    String currency,
    String imageUrl,
    int availableQuantity
) {}
