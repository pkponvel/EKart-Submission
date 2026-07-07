package com.ecommerce.cart.service;

import com.ecommerce.cart.domain.document.Cart;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Optional;

@Service
public class CartCacheService {

    private static final Logger log = LoggerFactory.getLogger(CartCacheService.class);
    private static final String KEY_PREFIX = "cart:user:";

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final Duration ttl;

    public CartCacheService(StringRedisTemplate redisTemplate,
                            ObjectMapper objectMapper,
                            @Value("${app.cart.cache-ttl-minutes:60}") long ttlMinutes) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
        this.ttl = Duration.ofMinutes(ttlMinutes);
    }

    public Optional<Cart> get(String userId) {
        try {
            String json = redisTemplate.opsForValue().get(KEY_PREFIX + userId);
            if (json == null) return Optional.empty();
            return Optional.of(objectMapper.readValue(json, Cart.class));
        } catch (Exception e) {
            log.warn("Failed to read cart from cache for user {}: {}", userId, e.getMessage());
            return Optional.empty();
        }
    }

    public void put(String userId, Cart cart) {
        try {
            String json = objectMapper.writeValueAsString(cart);
            redisTemplate.opsForValue().set(KEY_PREFIX + userId, json, ttl);
        } catch (Exception e) {
            log.warn("Failed to write cart to cache for user {}: {}", userId, e.getMessage());
        }
    }

    public void evict(String userId) {
        redisTemplate.delete(KEY_PREFIX + userId);
    }
}
