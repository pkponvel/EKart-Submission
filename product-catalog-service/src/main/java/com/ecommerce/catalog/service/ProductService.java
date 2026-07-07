package com.ecommerce.catalog.service;

import com.ecommerce.catalog.domain.entity.*;
import com.ecommerce.catalog.domain.enumtype.ImageType;
import com.ecommerce.catalog.domain.enumtype.PriceType;
import com.ecommerce.catalog.domain.enumtype.ProductStatus;
import com.ecommerce.catalog.dto.request.CreateProductRequest;
import com.ecommerce.catalog.dto.request.UpdateInventoryRequest;
import com.ecommerce.catalog.dto.request.UpdateProductRequest;
import com.ecommerce.catalog.dto.response.ProductResponse;
import com.ecommerce.catalog.dto.response.ProductSummaryResponse;
import com.ecommerce.catalog.exception.DuplicateResourceException;
import com.ecommerce.catalog.exception.ResourceNotFoundException;
import com.ecommerce.catalog.mapper.ProductMapper;
import com.ecommerce.catalog.repository.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
public class ProductService {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final BrandRepository brandRepository;
    private final InventoryRepository inventoryRepository;
    private final ProductPriceRepository productPriceRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final ProductMapper productMapper;

    public ProductService(ProductRepository productRepository,
                          CategoryRepository categoryRepository,
                          BrandRepository brandRepository,
                          InventoryRepository inventoryRepository,
                          ProductPriceRepository productPriceRepository,
                          OutboxEventRepository outboxEventRepository,
                          ProductMapper productMapper) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.brandRepository = brandRepository;
        this.inventoryRepository = inventoryRepository;
        this.productPriceRepository = productPriceRepository;
        this.outboxEventRepository = outboxEventRepository;
        this.productMapper = productMapper;
    }

    @Transactional(readOnly = true)
    public Page<ProductSummaryResponse> getProducts(Pageable pageable) {
        return productRepository.findByStatus(ProductStatus.ACTIVE, pageable)
                .map(productMapper::toProductSummaryResponse);
    }

    @Transactional(readOnly = true)
    public Page<ProductSummaryResponse> getProductsByCategory(String categoryId, Pageable pageable) {
        return productRepository.findByCategoryIdAndStatus(categoryId, ProductStatus.ACTIVE, pageable)
                .map(productMapper::toProductSummaryResponse);
    }

    @Transactional(readOnly = true)
    public ProductResponse getProductById(String productId) {
        Product product = productRepository.findByIdWithDetails(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));
        return productMapper.toProductResponse(product);
    }

    @Transactional(readOnly = true)
    public ProductResponse getProductBySlug(String slug) {
        Product product = productRepository.findBySlugWithDetails(slug)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + slug));
        return productMapper.toProductResponse(product);
    }

    @Transactional
    public ProductResponse createProduct(CreateProductRequest request) {
        if (productRepository.findBySku(request.sku()).isPresent()) {
            throw new DuplicateResourceException("Product SKU already exists: " + request.sku());
        }
        if (productRepository.findBySlug(request.slug()).isPresent()) {
            throw new DuplicateResourceException("Product slug already exists: " + request.slug());
        }

        Category category = categoryRepository.findById(request.categoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Category not found: " + request.categoryId()));

        Brand brand = null;
        if (request.brandId() != null) {
            brand = brandRepository.findById(request.brandId())
                    .orElseThrow(() -> new ResourceNotFoundException("Brand not found: " + request.brandId()));
        }

        Product product = Product.builder()
                .sku(request.sku())
                .name(request.name())
                .slug(request.slug())
                .description(request.description())
                .category(category)
                .brand(brand)
                .status(ProductStatus.ACTIVE)
                .build();
        productRepository.save(product);

        // Create inventory
        Inventory inventory = Inventory.builder()
                .product(product)
                .availableQuantity(request.availableQuantity())
                .reservedQuantity(0)
                .reorderLevel(10)
                .build();
        inventoryRepository.save(inventory);
        product.setInventory(inventory);

        // Create base price
        String currency = request.currency() != null ? request.currency() : "INR";
        ProductPrice price = ProductPrice.builder()
                .product(product)
                .priceType(PriceType.BASE)
                .amount(request.price())
                .currency(currency)
                .build();
        productPriceRepository.save(price);
        product.getPrices().add(price);

        // Create images
        if (request.images() != null) {
            for (CreateProductRequest.ProductImageRequest imgReq : request.images()) {
                ImageType imgType = imgReq.imageType() != null ? ImageType.valueOf(imgReq.imageType()) : ImageType.GALLERY;
                ProductImage image = ProductImage.builder()
                        .product(product)
                        .url(imgReq.url())
                        .altText(imgReq.altText())
                        .imageType(imgType)
                        .sortOrder(imgReq.sortOrder())
                        .build();
                product.getImages().add(image);
            }
            productRepository.save(product);
        }

        // Create attributes
        if (request.attributes() != null) {
            for (CreateProductRequest.ProductAttributeRequest attrReq : request.attributes()) {
                ProductAttribute attr = ProductAttribute.builder()
                        .product(product)
                        .attributeName(attrReq.attributeName())
                        .attributeValue(attrReq.attributeValue())
                        .build();
                product.getAttributes().add(attr);
            }
            productRepository.save(product);
        }

        // Publish event
        publishOutboxEvent("Product", product.getId(), "PRODUCT_CREATED",
                "{\"productId\":\"" + product.getId() + "\",\"sku\":\"" + product.getSku() + "\",\"name\":\"" + product.getName() + "\"}");

        return productMapper.toProductResponse(product);
    }

    @Transactional
    public ProductResponse updateProduct(String productId, UpdateProductRequest request) {
        Product product = productRepository.findByIdWithDetails(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));

        if (request.name() != null) product.setName(request.name());
        if (request.description() != null) product.setDescription(request.description());
        if (request.status() != null) product.setStatus(ProductStatus.valueOf(request.status()));

        if (request.categoryId() != null) {
            Category category = categoryRepository.findById(request.categoryId())
                    .orElseThrow(() -> new ResourceNotFoundException("Category not found: " + request.categoryId()));
            product.setCategory(category);
        }

        if (request.brandId() != null) {
            Brand brand = brandRepository.findById(request.brandId())
                    .orElseThrow(() -> new ResourceNotFoundException("Brand not found: " + request.brandId()));
            product.setBrand(brand);
        }

        if (request.price() != null) {
            String currency = request.currency() != null ? request.currency() : "INR";
            ProductPrice newPrice = ProductPrice.builder()
                    .product(product)
                    .priceType(PriceType.BASE)
                    .amount(request.price())
                    .currency(currency)
                    .build();
            productPriceRepository.save(newPrice);
            product.getPrices().add(newPrice);
        }

        productRepository.save(product);

        publishOutboxEvent("Product", product.getId(), "PRODUCT_UPDATED",
                "{\"productId\":\"" + product.getId() + "\",\"sku\":\"" + product.getSku() + "\"}");

        return productMapper.toProductResponse(product);
    }

    @Transactional
    public void deleteProduct(String productId) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));
        product.setStatus(ProductStatus.DELETED);
        productRepository.save(product);

        publishOutboxEvent("Product", product.getId(), "PRODUCT_DELETED",
                "{\"productId\":\"" + product.getId() + "\"}");
    }

    @Transactional
    public void updateInventory(String productId, UpdateInventoryRequest request) {
        Inventory inventory = inventoryRepository.findByProductId(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Inventory not found for product: " + productId));

        inventory.setAvailableQuantity(request.availableQuantity());
        if (request.reservedQuantity() != null) inventory.setReservedQuantity(request.reservedQuantity());
        if (request.reorderLevel() != null) inventory.setReorderLevel(request.reorderLevel());
        inventoryRepository.save(inventory);

        publishOutboxEvent("Product", productId, "PRODUCT_INVENTORY_CHANGED",
                "{\"productId\":\"" + productId + "\",\"availableQuantity\":" + request.availableQuantity() + "}");
    }

    private void publishOutboxEvent(String aggregateType, String aggregateId, String eventType, String payload) {
        OutboxEvent event = OutboxEvent.builder()
                .aggregateType(aggregateType)
                .aggregateId(aggregateId)
                .eventType(eventType)
                .payload(payload)
                .build();
        outboxEventRepository.save(event);
    }
}
