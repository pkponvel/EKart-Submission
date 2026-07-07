package com.ecommerce.order.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record CheckoutRequest(
    @NotNull AddressSnapshot shippingAddress,
    AddressSnapshot billingAddress,
    String idempotencyKey
) {
    public record AddressSnapshot(
        @NotBlank String recipientName,
        String phoneNumber,
        @NotBlank String line1,
        String line2,
        @NotBlank String city,
        String state,
        @NotBlank String postalCode,
        @NotBlank String country
    ) {}
}
