package com.ecommerce.catalog.dto.response;

import java.util.List;

public record CategoryResponse(
    String id,
    String name,
    String slug,
    String description,
    String parentId,
    List<CategoryResponse> children
) {}
