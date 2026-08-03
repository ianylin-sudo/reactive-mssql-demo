package com.example.demo.service;

/** Thrown when a create request's SKU already exists. Mapped to 409 by ProblemDetailFilter. */
public class DuplicateSkuException extends RuntimeException {

    public DuplicateSkuException(String sku) {
        super("A product with sku '" + sku + "' already exists");
    }
}
