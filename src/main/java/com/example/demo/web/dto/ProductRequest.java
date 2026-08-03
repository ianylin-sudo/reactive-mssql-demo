package com.example.demo.web.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

/** Body for POST /api/products. All fields required. */
public record ProductRequest(

        @NotBlank(message = "sku is required")
        String sku,

        @NotBlank(message = "name is required")
        String name,

        String description,

        @NotNull(message = "price is required")
        @Positive(message = "price must be greater than zero")
        BigDecimal price,

        @NotNull(message = "stockQuantity is required")
        @PositiveOrZero(message = "stockQuantity cannot be negative")
        Integer stockQuantity
) {
}
