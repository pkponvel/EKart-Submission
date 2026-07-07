package com.ecommerce.cart.domain.document;

import com.ecommerce.cart.domain.enumtype.CartStatus;
import lombok.*;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Document(collection = "carts")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Cart {

    @Id
    private String id;

    @Indexed(unique = true)
    private String userId;

    private CartStatus status;

    @Builder.Default
    private List<CartItem> items = new ArrayList<>();

    private Instant createdAt;
    private Instant updatedAt;
}
