package com.ecommerce.catalog.dto.request;

import com.ecommerce.catalog.domain.enumtype.PriceType;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.util.List;

public record CreateProductRequest(
    @NotBlank @Size(max = 50) String sku,
    @NotBlank @Size(max = 255) String name,
    @NotBlank @Size(max = 280) String slug,
    String description,
    @NotBlank String categoryId,
    String brandId,
    @NotNull @DecimalMin("0.01") BigDecimal price,
    @Size(max = 3) String currency,
    @Min(0) int availableQuantity,
    List<ProductImageRequest> images,
    List<ProductAttributeRequest> attributes
) {
    public record ProductImageRequest(
        @NotBlank String url,
        String altText,
        String imageType,
        int sortOrder
    ) {}

    public record ProductAttributeRequest(
        @NotBlank String attributeName,
        @NotBlank String attributeValue
    ) {}
}
