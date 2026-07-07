package com.ecommerce.catalog.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record UpdateInventoryRequest(
    @NotNull @Min(0) Integer availableQuantity,
    @Min(0) Integer reservedQuantity,
    @Min(0) Integer reorderLevel
) {}
