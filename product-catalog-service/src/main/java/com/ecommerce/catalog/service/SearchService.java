package com.ecommerce.catalog.service;

import com.ecommerce.catalog.dto.response.ProductSummaryResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.Collections;

/**
 * Search service using Elasticsearch.
 * Currently a stub — full implementation requires Elasticsearch client configuration.
 * Will be wired once the ES index is created and documents are synced.
 */
@Service
public class SearchService {

    public Page<ProductSummaryResponse> searchProducts(String query, String categoryId,
                                                        java.math.BigDecimal minPrice, java.math.BigDecimal maxPrice,
                                                        Pageable pageable) {
        // TODO: Implement Elasticsearch query using ElasticsearchClient
        // For now, return empty results — full implementation in integration phase
        return new PageImpl<>(Collections.emptyList(), pageable, 0);
    }
}
