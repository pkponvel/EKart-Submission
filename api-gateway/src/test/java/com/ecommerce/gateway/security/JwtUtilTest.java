package com.ecommerce.gateway.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.crypto.SecretKey;
import java.util.Base64;
import java.util.Date;
import java.util.List;

import static org.assertj.core.api.Assertions.*;

class JwtUtilTest {

    private static final String SECRET = "c2VjcmV0LWtleS1mb3ItZGV2ZWxvcG1lbnQtb25seS1jaGFuZ2UtaW4tcHJvZHVjdGlvbg==";
    private static final String DIFFERENT_SECRET = "YW5vdGhlci1zZWNyZXQta2V5LWZvci10ZXN0aW5nLW11c3QtYmUtbG9uZy1lbm91Z2g=";

    private JwtUtil jwtUtil;
    private SecretKey signingKey;

    @BeforeEach
    void setUp() {
        jwtUtil = new JwtUtil(SECRET);
        signingKey = Keys.hmacShaKeyFor(Base64.getDecoder().decode(SECRET));
    }

    private String createToken(String userId, String email, List<String> roles, Date expiration) {
        return Jwts.builder()
                .subject(userId)
                .claim("email", email)
                .claim("roles", roles)
                .issuedAt(new Date())
                .expiration(expiration)
                .signWith(signingKey)
                .compact();
    }

    @Test
    void validateToken_validToken() {
        String token = createToken("user-1", "test@example.com", List.of("CUSTOMER"),
                new Date(System.currentTimeMillis() + 3600000));

        assertThat(jwtUtil.isTokenValid(token)).isTrue();
    }

    @Test
    void validateToken_expiredToken() {
        String token = createToken("user-1", "test@example.com", List.of("CUSTOMER"),
                new Date(System.currentTimeMillis() - 1000));

        assertThat(jwtUtil.isTokenValid(token)).isFalse();
    }

    @Test
    void validateToken_invalidSignature() {
        SecretKey wrongKey = Keys.hmacShaKeyFor(Base64.getDecoder().decode(DIFFERENT_SECRET));
        String token = Jwts.builder()
                .subject("user-1")
                .claim("email", "test@example.com")
                .claim("roles", List.of("CUSTOMER"))
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 3600000))
                .signWith(wrongKey)
                .compact();

        assertThat(jwtUtil.isTokenValid(token)).isFalse();
    }

    @Test
    void extractUserId_success() {
        String token = createToken("user-42", "test@example.com", List.of("ADMIN"),
                new Date(System.currentTimeMillis() + 3600000));

        assertThat(jwtUtil.extractUserId(token)).isEqualTo("user-42");
    }

    @Test
    void extractEmail_success() {
        String token = createToken("user-1", "admin@shop.com", List.of("ADMIN"),
                new Date(System.currentTimeMillis() + 3600000));

        assertThat(jwtUtil.extractEmail(token)).isEqualTo("admin@shop.com");
    }

    @Test
    void extractRoles_success() {
        String token = createToken("user-1", "test@example.com", List.of("ADMIN", "CUSTOMER"),
                new Date(System.currentTimeMillis() + 3600000));

        assertThat(jwtUtil.extractRoles(token)).containsExactlyInAnyOrder("ADMIN", "CUSTOMER");
    }
}
