package com.ecommerce.catalog.mapper;

import com.ecommerce.catalog.domain.entity.*;
import com.ecommerce.catalog.domain.enumtype.ImageType;
import com.ecommerce.catalog.domain.enumtype.PriceType;
import com.ecommerce.catalog.dto.response.CategoryResponse;
import com.ecommerce.catalog.dto.response.ProductResponse;
import com.ecommerce.catalog.dto.response.ProductSummaryResponse;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;

@Component
public class ProductMapper {

    public ProductResponse toProductResponse(Product product) {
        BigDecimal price = BigDecimal.ZERO;
        String currency = "INR";
        if (product.getPrices() != null && !product.getPrices().isEmpty()) {
            ProductPrice currentPrice = product.getPrices().stream()
                    .filter(p -> p.getPriceType() == PriceType.BASE)
                    .findFirst()
                    .orElse(product.getPrices().get(0));
            price = currentPrice.getAmount();
            currency = currentPrice.getCurrency();
        }

        int availableQty = product.getInventory() != null ? product.getInventory().getAvailableQuantity() : 0;

        List<ProductResponse.ImageResponse> images = product.getImages() != null
                ? product.getImages().stream().map(this::toImageResponse).toList()
                : Collections.emptyList();

        List<ProductResponse.AttributeResponse> attributes = product.getAttributes() != null
                ? product.getAttributes().stream().map(this::toAttributeResponse).toList()
                : Collections.emptyList();

        return new ProductResponse(
                product.getId(),
                product.getSku(),
                product.getName(),
                product.getSlug(),
                product.getDescription(),
                product.getStatus().name(),
                product.getCategory() != null ? product.getCategory().getId() : null,
                product.getCategory() != null ? product.getCategory().getName() : null,
                product.getBrand() != null ? product.getBrand().getId() : null,
                product.getBrand() != null ? product.getBrand().getName() : null,
                price,
                currency,
                availableQty,
                images,
                attributes,
                product.getCreatedAt()
        );
    }

    public ProductSummaryResponse toProductSummaryResponse(Product product) {
        BigDecimal price = BigDecimal.ZERO;
        String currency = "INR";
        if (product.getPrices() != null && !product.getPrices().isEmpty()) {
            ProductPrice currentPrice = product.getPrices().stream()
                    .filter(p -> p.getPriceType() == PriceType.BASE)
                    .findFirst()
                    .orElse(product.getPrices().get(0));
            price = currentPrice.getAmount();
            currency = currentPrice.getCurrency();
        }

        String imageUrl = product.getImages() != null
                ? product.getImages().stream()
                    .filter(i -> i.getImageType() == ImageType.PRIMARY)
                    .findFirst()
                    .map(ProductImage::getUrl)
                    .orElse(product.getImages().isEmpty() ? null : product.getImages().get(0).getUrl())
                : null;

        int availableQty = product.getInventory() != null ? product.getInventory().getAvailableQuantity() : 0;

        return new ProductSummaryResponse(
                product.getId(),
                product.getSku(),
                product.getName(),
                product.getSlug(),
                product.getStatus().name(),
                product.getCategory() != null ? product.getCategory().getName() : null,
                product.getBrand() != null ? product.getBrand().getName() : null,
                price,
                currency,
                imageUrl,
                availableQty
        );
    }

    public CategoryResponse toCategoryResponse(Category category) {
        List<CategoryResponse> children = category.getChildren() != null
                ? category.getChildren().stream().map(this::toCategoryResponse).toList()
                : Collections.emptyList();

        return new CategoryResponse(
                category.getId(),
                category.getName(),
                category.getSlug(),
                category.getDescription(),
                category.getParent() != null ? category.getParent().getId() : null,
                children
        );
    }

    private ProductResponse.ImageResponse toImageResponse(ProductImage img) {
        return new ProductResponse.ImageResponse(img.getId(), img.getUrl(), img.getAltText(),
                img.getImageType().name(), img.getSortOrder());
    }

    private ProductResponse.AttributeResponse toAttributeResponse(ProductAttribute attr) {
        return new ProductResponse.AttributeResponse(attr.getId(), attr.getAttributeName(), attr.getAttributeValue());
    }
}
