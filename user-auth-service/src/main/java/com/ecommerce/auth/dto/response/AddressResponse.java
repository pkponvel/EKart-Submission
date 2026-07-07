package com.ecommerce.auth.dto.response;

public record AddressResponse(
    String id,
    String type,
    String line1,
    String line2,
    String city,
    String state,
    String postalCode,
    String country,
    boolean isDefault
) {}
