package com.ecommerce.auth.dto.response;

import java.time.Instant;
import java.util.List;

public record UserResponse(
    String id,
    String email,
    String firstName,
    String lastName,
    String phoneNumber,
    String profileImageUrl,
    String status,
    boolean emailVerified,
    List<String> roles,
    Instant createdAt
) {}
