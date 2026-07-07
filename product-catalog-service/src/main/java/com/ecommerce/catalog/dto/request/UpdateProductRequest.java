package com.ecommerce.catalog.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

public record UpdateProductRequest(
    @Size(max = 255) String name,
    String description,
    String categoryId,
    String brandId,
    String status,
    @DecimalMin("0.01") BigDecimal price,
    @Size(max = 3) String currency,
    List<CreateProductRequest.ProductImageRequest> images,
    List<CreateProductRequest.ProductAttributeRequest> attributes
) {}
