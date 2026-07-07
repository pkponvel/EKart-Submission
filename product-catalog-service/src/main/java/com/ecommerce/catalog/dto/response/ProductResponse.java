package com.ecommerce.catalog.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

public record ProductResponse(
    String id,
    String sku,
    String name,
    String slug,
    String description,
    String status,
    String categoryId,
    String categoryName,
    String brandId,
    String brandName,
    BigDecimal price,
    String currency,
    int availableQuantity,
    List<ImageResponse> images,
    List<AttributeResponse> attributes,
    Instant createdAt
) {
    public record ImageResponse(
        String id,
        String url,
        String altText,
        String imageType,
        int sortOrder
    ) {}

    public record AttributeResponse(
        String id,
        String attributeName,
        String attributeValue
    ) {}
}
