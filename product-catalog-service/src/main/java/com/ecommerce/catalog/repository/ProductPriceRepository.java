package com.ecommerce.catalog.repository;

import com.ecommerce.catalog.domain.entity.ProductPrice;
import com.ecommerce.catalog.domain.enumtype.PriceType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProductPriceRepository extends JpaRepository<ProductPrice, String> {

    List<ProductPrice> findByProductId(String productId);

    @Query("SELECT pp FROM ProductPrice pp WHERE pp.product.id = :productId AND pp.priceType = :priceType " +
           "AND pp.validFrom <= CURRENT_TIMESTAMP AND (pp.validTo IS NULL OR pp.validTo > CURRENT_TIMESTAMP) " +
           "ORDER BY pp.validFrom DESC")
    Optional<ProductPrice> findCurrentPrice(String productId, PriceType priceType);
}
