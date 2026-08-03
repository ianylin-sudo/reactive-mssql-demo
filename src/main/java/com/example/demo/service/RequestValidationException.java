package com.example.demo.service;

/**
 * Thrown for business-rule validation failures that bean validation can't express. Mapped to 400.
 */
public class RequestValidationException extends RuntimeException {

    public RequestValidationException(String message) {
        super(message);
    }
}
