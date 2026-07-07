package com.ecommerce.catalog.repository;

import com.ecommerce.catalog.domain.entity.ProductAttribute;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ProductAttributeRepository extends JpaRepository<ProductAttribute, String> {

    List<ProductAttribute> findByProductId(String productId);
}
