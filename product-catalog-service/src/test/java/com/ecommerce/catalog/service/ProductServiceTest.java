package com.ecommerce.catalog.service;

import com.ecommerce.catalog.domain.entity.*;
import com.ecommerce.catalog.domain.enumtype.PriceType;
import com.ecommerce.catalog.domain.enumtype.ProductStatus;
import com.ecommerce.catalog.dto.request.CreateProductRequest;
import com.ecommerce.catalog.dto.response.ProductResponse;
import com.ecommerce.catalog.exception.DuplicateResourceException;
import com.ecommerce.catalog.exception.ResourceNotFoundException;
import com.ecommerce.catalog.mapper.ProductMapper;
import com.ecommerce.catalog.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock private ProductRepository productRepository;
    @Mock private CategoryRepository categoryRepository;
    @Mock private BrandRepository brandRepository;
    @Mock private InventoryRepository inventoryRepository;
    @Mock private ProductPriceRepository productPriceRepository;
    @Mock private OutboxEventRepository outboxEventRepository;

    private ProductService productService;
    private ProductMapper productMapper;

    @BeforeEach
    void setUp() {
        productMapper = new ProductMapper();
        productService = new ProductService(productRepository, categoryRepository, brandRepository,
                inventoryRepository, productPriceRepository, outboxEventRepository, productMapper);
    }

    @Test
    void createProduct_shouldSucceed_whenValidRequest() {
        CreateProductRequest request = new CreateProductRequest(
                "SKU-001", "Test Product", "test-product", "Description",
                "cat-1", "brand-1", new BigDecimal("999.99"), "INR", 50,
                List.of(), List.of()
        );

        Category category = Category.builder().id("cat-1").name("Electronics").slug("electronics").build();
        Brand brand = Brand.builder().id("brand-1").name("TestBrand").slug("testbrand").build();

        when(productRepository.findBySku("SKU-001")).thenReturn(Optional.empty());
        when(productRepository.findBySlug("test-product")).thenReturn(Optional.empty());
        when(categoryRepository.findById("cat-1")).thenReturn(Optional.of(category));
        when(brandRepository.findById("brand-1")).thenReturn(Optional.of(brand));
        when(productRepository.save(any(Product.class))).thenAnswer(inv -> {
            Product p = inv.getArgument(0);
            if (p.getId() == null) p.setId("prod-1");
            p.setCreatedAt(Instant.now());
            p.setUpdatedAt(Instant.now());
            p.setImages(new ArrayList<>());
            p.setAttributes(new ArrayList<>());
            return p;
        });
        when(inventoryRepository.save(any(Inventory.class))).thenAnswer(inv -> inv.getArgument(0));
        when(productPriceRepository.save(any(ProductPrice.class))).thenAnswer(inv -> {
            ProductPrice pp = inv.getArgument(0);
            pp.setId("price-1");
            return pp;
        });
        when(outboxEventRepository.save(any(OutboxEvent.class))).thenAnswer(inv -> inv.getArgument(0));

        ProductResponse response = productService.createProduct(request);

        assertThat(response.sku()).isEqualTo("SKU-001");
        assertThat(response.name()).isEqualTo("Test Product");
        assertThat(response.categoryName()).isEqualTo("Electronics");
        verify(productRepository, atLeastOnce()).save(any(Product.class));
        verify(outboxEventRepository).save(any(OutboxEvent.class));
    }

    @Test
    void createProduct_shouldThrow_whenSkuExists() {
        CreateProductRequest request = new CreateProductRequest(
                "SKU-DUP", "Dup", "dup", "Desc", "cat-1", null,
                BigDecimal.TEN, "INR", 10, null, null
        );

        when(productRepository.findBySku("SKU-DUP")).thenReturn(Optional.of(new Product()));

        assertThatThrownBy(() -> productService.createProduct(request))
                .isInstanceOf(DuplicateResourceException.class);
    }

    @Test
    void getProductById_shouldThrow_whenNotFound() {
        when(productRepository.findByIdWithDetails("nonexistent")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productService.getProductById("nonexistent"))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
