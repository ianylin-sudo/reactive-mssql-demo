package com.example.demo.web.dto;

import jakarta.validation.constraints.NotNull;

/** Body for PATCH /api/products/{id}/stock, e.g. {"delta": -5} to decrement by 5. */
public record StockAdjustmentRequest(

        @NotNull(message = "delta is required")
        Integer delta
) {
}
