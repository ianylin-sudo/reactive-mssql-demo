package com.example.demo.service;

/** Thrown when a product lookup misses. Mapped to 404 by ProblemDetailFilter. */
public class ProductNotFoundException extends RuntimeException {

    public ProductNotFoundException(Object identifier) {
        super("No product found for '" + identifier + "'");
    }
}
