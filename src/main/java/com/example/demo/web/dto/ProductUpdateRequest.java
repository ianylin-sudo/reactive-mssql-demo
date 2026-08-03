package com.example.demo.web.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

/**
 * Body for PUT /api/products/{id}. This is a partial update — any field left
 * null in the request body is left unchanged on the stored row. sku is
 * intentionally excluded; it's immutable once created.
 */
public record ProductUpdateRequest(

        String name,

        String description,

        @Positive(message = "price must be greater than zero")
        BigDecimal price,

        @PositiveOrZero(message = "stockQuantity cannot be negative")
        Integer stockQuantity
) {
}
