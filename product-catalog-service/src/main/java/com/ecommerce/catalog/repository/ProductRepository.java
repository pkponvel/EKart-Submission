package com.ecommerce.catalog.repository;

import com.ecommerce.catalog.domain.entity.Product;
import com.ecommerce.catalog.domain.enumtype.ProductStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ProductRepository extends JpaRepository<Product, String> {

    Optional<Product> findBySlug(String slug);

    Optional<Product> findBySku(String sku);

    Page<Product> findByCategoryIdAndStatus(String categoryId, ProductStatus status, Pageable pageable);

    Page<Product> findByStatus(ProductStatus status, Pageable pageable);

    @Query("SELECT p FROM Product p LEFT JOIN FETCH p.images LEFT JOIN FETCH p.prices LEFT JOIN FETCH p.inventory WHERE p.id = :id")
    Optional<Product> findByIdWithDetails(String id);

    @Query("SELECT p FROM Product p LEFT JOIN FETCH p.images LEFT JOIN FETCH p.prices LEFT JOIN FETCH p.inventory WHERE p.slug = :slug")
    Optional<Product> findBySlugWithDetails(String slug);
}
