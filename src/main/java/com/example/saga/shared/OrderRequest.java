package com.example.saga.shared;

import java.util.Objects;

/** What a customer asks for: one product line and the amount to charge. */
public record OrderRequest(String orderId, String customerId, String sku, int quantity, long amount) {

    public OrderRequest {
        Objects.requireNonNull(orderId, "orderId");
        Objects.requireNonNull(customerId, "customerId");
        Objects.requireNonNull(sku, "sku");
        if (quantity <= 0 || amount <= 0) {
            throw new IllegalArgumentException("quantity and amount must be positive");
        }
    }
}
