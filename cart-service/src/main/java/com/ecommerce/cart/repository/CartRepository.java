package com.ecommerce.cart.repository;

import com.ecommerce.cart.domain.document.Cart;
import com.ecommerce.cart.domain.enumtype.CartStatus;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CartRepository extends MongoRepository<Cart, String> {

    Optional<Cart> findByUserIdAndStatus(String userId, CartStatus status);

    Optional<Cart> findByUserId(String userId);
}
