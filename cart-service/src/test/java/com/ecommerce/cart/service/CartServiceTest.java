package com.ecommerce.cart.service;

import com.ecommerce.cart.domain.document.Cart;
import com.ecommerce.cart.domain.document.CartItem;
import com.ecommerce.cart.domain.enumtype.CartStatus;
import com.ecommerce.cart.dto.request.AddCartItemRequest;
import com.ecommerce.cart.dto.request.UpdateCartItemRequest;
import com.ecommerce.cart.dto.response.CartResponse;
import com.ecommerce.cart.exception.CartOperationException;
import com.ecommerce.cart.exception.ResourceNotFoundException;
import com.ecommerce.cart.mapper.CartMapper;
import com.ecommerce.cart.repository.CartRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CartServiceTest {

    @Mock private CartRepository cartRepository;
    @Mock private CartCacheService cartCacheService;
    @Mock private ProductClient productClient;
    @Mock private KafkaTemplate<String, Object> kafkaTemplate;

    private CartService cartService;

    @BeforeEach
    void setUp() {
        CartMapper cartMapper = new CartMapper();
        cartService = new CartService(cartRepository, cartCacheService, productClient, cartMapper, kafkaTemplate);
    }

    @Test
    void addItem_shouldSucceed_whenProductAvailable() {
        String userId = "user-1";
        AddCartItemRequest request = new AddCartItemRequest("prod-1", 2);

        ProductClient.ProductInfo product = new ProductClient.ProductInfo(
                "prod-1", "SKU-001", "Test Product", "test-product",
                "ACTIVE", new BigDecimal("499.99"), "INR", 50, "http://img.com/1.jpg"
        );

        Cart cart = Cart.builder()
                .id("cart-1")
                .userId(userId)
                .status(CartStatus.ACTIVE)
                .items(new ArrayList<>())
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();

        when(productClient.getProduct("prod-1")).thenReturn(product);
        when(cartCacheService.get(userId)).thenReturn(Optional.empty());
        when(cartRepository.findByUserIdAndStatus(userId, CartStatus.ACTIVE)).thenReturn(Optional.of(cart));
        when(cartRepository.save(any(Cart.class))).thenAnswer(inv -> inv.getArgument(0));

        CartResponse response = cartService.addItem(userId, request);

        assertThat(response.items()).hasSize(1);
        assertThat(response.items().get(0).productId()).isEqualTo("prod-1");
        assertThat(response.items().get(0).quantity()).isEqualTo(2);
        verify(cartRepository).save(any(Cart.class));
    }

    @Test
    void addItem_shouldThrow_whenProductNotFound() {
        when(productClient.getProduct("nonexistent")).thenReturn(null);

        assertThatThrownBy(() -> cartService.addItem("user-1", new AddCartItemRequest("nonexistent", 1)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void addItem_shouldThrow_whenInsufficientStock() {
        ProductClient.ProductInfo product = new ProductClient.ProductInfo(
                "prod-1", "SKU-001", "Test", "test", "ACTIVE",
                BigDecimal.TEN, "INR", 1, null
        );
        when(productClient.getProduct("prod-1")).thenReturn(product);

        assertThatThrownBy(() -> cartService.addItem("user-1", new AddCartItemRequest("prod-1", 5)))
                .isInstanceOf(CartOperationException.class)
                .hasMessageContaining("Insufficient stock");
    }

    @Test
    void removeItem_shouldThrow_whenItemNotFound() {
        Cart cart = Cart.builder()
                .id("cart-1").userId("user-1").status(CartStatus.ACTIVE)
                .items(new ArrayList<>()).createdAt(Instant.now()).updatedAt(Instant.now()).build();

        when(cartCacheService.get("user-1")).thenReturn(Optional.of(cart));

        assertThatThrownBy(() -> cartService.removeItem("user-1", "nonexistent"))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
