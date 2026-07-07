package com.ecommerce.cart.domain.document;

import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CartItem {

    private String id;
    private String productId;
    private String sku;
    private String productName;
    private String imageUrl;
    private BigDecimal unitPrice;
    private String currency;
    private int quantity;
    private Instant addedAt;
}
