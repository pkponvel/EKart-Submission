package com.ecommerce.catalog.controller;

import com.ecommerce.catalog.dto.request.CreateProductRequest;
import com.ecommerce.catalog.dto.request.UpdateInventoryRequest;
import com.ecommerce.catalog.dto.request.UpdateProductRequest;
import com.ecommerce.catalog.dto.response.ProductResponse;
import com.ecommerce.catalog.dto.response.ProductSummaryResponse;
import com.ecommerce.catalog.service.ProductService;
import com.ecommerce.catalog.service.SearchService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;

@RestController
@RequestMapping("/api/v1")
public class ProductController {

    private final ProductService productService;
    private final SearchService searchService;

    public ProductController(ProductService productService, SearchService searchService) {
        this.productService = productService;
        this.searchService = searchService;
    }

    // Public endpoints
    @GetMapping("/products")
    public ResponseEntity<Page<ProductSummaryResponse>> getProducts(Pageable pageable) {
        return ResponseEntity.ok(productService.getProducts(pageable));
    }

    @GetMapping("/products/{productId}")
    public ResponseEntity<ProductResponse> getProductById(@PathVariable String productId) {
        return ResponseEntity.ok(productService.getProductById(productId));
    }

    @GetMapping("/products/slug/{slug}")
    public ResponseEntity<ProductResponse> getProductBySlug(@PathVariable String slug) {
        return ResponseEntity.ok(productService.getProductBySlug(slug));
    }

    @GetMapping("/categories/{categoryId}/products")
    public ResponseEntity<Page<ProductSummaryResponse>> getProductsByCategory(
            @PathVariable String categoryId, Pageable pageable) {
        return ResponseEntity.ok(productService.getProductsByCategory(categoryId, pageable));
    }

    @GetMapping("/search/products")
    public ResponseEntity<Page<ProductSummaryResponse>> searchProducts(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String categoryId,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            Pageable pageable) {
        return ResponseEntity.ok(searchService.searchProducts(q, categoryId, minPrice, maxPrice, pageable));
    }

    // Admin endpoints
    @PostMapping("/admin/products")
    public ResponseEntity<ProductResponse> createProduct(@Valid @RequestBody CreateProductRequest request) {
        ProductResponse response = productService.createProduct(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PutMapping("/admin/products/{productId}")
    public ResponseEntity<ProductResponse> updateProduct(@PathVariable String productId,
                                                          @Valid @RequestBody UpdateProductRequest request) {
        return ResponseEntity.ok(productService.updateProduct(productId, request));
    }

    @DeleteMapping("/admin/products/{productId}")
    public ResponseEntity<Void> deleteProduct(@PathVariable String productId) {
        productService.deleteProduct(productId);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/admin/inventory/{productId}")
    public ResponseEntity<Void> updateInventory(@PathVariable String productId,
                                                 @Valid @RequestBody UpdateInventoryRequest request) {
        productService.updateInventory(productId, request);
        return ResponseEntity.ok().build();
    }
}
