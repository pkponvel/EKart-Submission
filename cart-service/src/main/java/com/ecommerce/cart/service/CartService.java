package com.ecommerce.cart.service;

import com.ecommerce.cart.domain.document.Cart;
import com.ecommerce.cart.domain.document.CartItem;
import com.ecommerce.cart.domain.enumtype.CartStatus;
import com.ecommerce.cart.dto.request.AddCartItemRequest;
import com.ecommerce.cart.dto.request.UpdateCartItemRequest;
import com.ecommerce.cart.dto.response.CartResponse;
import com.ecommerce.cart.dto.response.CartSnapshotResponse;
import com.ecommerce.cart.exception.CartOperationException;
import com.ecommerce.cart.exception.ResourceNotFoundException;
import com.ecommerce.cart.mapper.CartMapper;
import com.ecommerce.cart.repository.CartRepository;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Service
public class CartService {

    private final CartRepository cartRepository;
    private final CartCacheService cartCacheService;
    private final ProductClient productClient;
    private final CartMapper cartMapper;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    public CartService(CartRepository cartRepository,
                       CartCacheService cartCacheService,
                       ProductClient productClient,
                       CartMapper cartMapper,
                       KafkaTemplate<String, Object> kafkaTemplate) {
        this.cartRepository = cartRepository;
        this.cartCacheService = cartCacheService;
        this.productClient = productClient;
        this.cartMapper = cartMapper;
        this.kafkaTemplate = kafkaTemplate;
    }

    public CartResponse getCart(String userId) {
        Cart cart = getOrCreateCart(userId);
        return cartMapper.toCartResponse(cart);
    }

    public CartResponse addItem(String userId, AddCartItemRequest request) {
        // Validate product exists and is available
        ProductClient.ProductInfo product = productClient.getProduct(request.productId());
        if (product == null) {
            throw new ResourceNotFoundException("Product not found: " + request.productId());
        }
        if (!"ACTIVE".equals(product.status())) {
            throw new CartOperationException("Product is not available: " + request.productId());
        }
        if (product.availableQuantity() < request.quantity()) {
            throw new CartOperationException("Insufficient stock for product: " + request.productId());
        }

        Cart cart = getOrCreateCart(userId);

        // Check if item already in cart
        CartItem existingItem = cart.getItems().stream()
                .filter(item -> item.getProductId().equals(request.productId()))
                .findFirst()
                .orElse(null);

        if (existingItem != null) {
            existingItem.setQuantity(existingItem.getQuantity() + request.quantity());
            existingItem.setUnitPrice(product.price());
        } else {
            CartItem newItem = CartItem.builder()
                    .id(UUID.randomUUID().toString())
                    .productId(product.id())
                    .sku(product.sku())
                    .productName(product.name())
                    .imageUrl(product.imageUrl())
                    .unitPrice(product.price())
                    .currency(product.currency() != null ? product.currency() : "INR")
                    .quantity(request.quantity())
                    .addedAt(Instant.now())
                    .build();
            cart.getItems().add(newItem);
        }

        cart.setUpdatedAt(Instant.now());
        cartRepository.save(cart);
        cartCacheService.put(userId, cart);

        publishCartEvent(userId, "cart.updated.v1");
        return cartMapper.toCartResponse(cart);
    }

    public CartResponse updateItem(String userId, String itemId, UpdateCartItemRequest request) {
        Cart cart = getOrCreateCart(userId);

        CartItem item = cart.getItems().stream()
                .filter(i -> i.getId().equals(itemId))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Cart item not found: " + itemId));

        item.setQuantity(request.quantity());
        cart.setUpdatedAt(Instant.now());
        cartRepository.save(cart);
        cartCacheService.put(userId, cart);

        publishCartEvent(userId, "cart.updated.v1");
        return cartMapper.toCartResponse(cart);
    }

    public CartResponse removeItem(String userId, String itemId) {
        Cart cart = getOrCreateCart(userId);

        boolean removed = cart.getItems().removeIf(item -> item.getId().equals(itemId));
        if (!removed) {
            throw new ResourceNotFoundException("Cart item not found: " + itemId);
        }

        cart.setUpdatedAt(Instant.now());
        cartRepository.save(cart);
        cartCacheService.put(userId, cart);

        publishCartEvent(userId, "cart.updated.v1");
        return cartMapper.toCartResponse(cart);
    }

    public void clearCart(String userId) {
        Cart cart = getOrCreateCart(userId);
        cart.getItems().clear();
        cart.setUpdatedAt(Instant.now());
        cartRepository.save(cart);
        cartCacheService.evict(userId);
    }

    public CartSnapshotResponse getCartSnapshot(String userId) {
        Cart cart = cartRepository.findByUserIdAndStatus(userId, CartStatus.ACTIVE)
                .orElseThrow(() -> new ResourceNotFoundException("No active cart for user: " + userId));

        // Mark cart as checked out
        cart.setStatus(CartStatus.CHECKED_OUT);
        cart.setUpdatedAt(Instant.now());
        cartRepository.save(cart);
        cartCacheService.evict(userId);

        publishCartEvent(userId, "cart.checked-out.v1");
        return cartMapper.toCartSnapshotResponse(cart);
    }

    private Cart getOrCreateCart(String userId) {
        // Try cache first
        return cartCacheService.get(userId)
                .filter(c -> c.getStatus() == CartStatus.ACTIVE)
                .orElseGet(() -> {
                    Cart cart = cartRepository.findByUserIdAndStatus(userId, CartStatus.ACTIVE)
                            .orElseGet(() -> {
                                Cart newCart = Cart.builder()
                                        .userId(userId)
                                        .status(CartStatus.ACTIVE)
                                        .createdAt(Instant.now())
                                        .updatedAt(Instant.now())
                                        .build();
                                return cartRepository.save(newCart);
                            });
                    cartCacheService.put(userId, cart);
                    return cart;
                });
    }

    private void publishCartEvent(String userId, String topic) {
        try {
            Map<String, Object> event = Map.of(
                    "eventId", UUID.randomUUID().toString(),
                    "eventType", topic.replace(".", "_").toUpperCase(),
                    "source", "cart-service",
                    "occurredAt", Instant.now().toString(),
                    "partitionKey", userId,
                    "payload", Map.of("userId", userId)
            );
            kafkaTemplate.send(topic, userId, event);
        } catch (Exception e) {
            // Log but don't fail the operation
            org.slf4j.LoggerFactory.getLogger(CartService.class)
                    .warn("Failed to publish cart event: {}", e.getMessage());
        }
    }
}
