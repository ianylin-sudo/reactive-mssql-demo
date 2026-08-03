package com.example.demo.service;

import java.time.Clock;
import java.time.LocalDateTime;

import com.example.demo.domain.Product;
import com.example.demo.repository.ProductRepository;
import com.example.demo.web.dto.ProductRequest;
import com.example.demo.web.dto.ProductUpdateRequest;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Service
public class ProductService {

    private final ProductRepository repository;
    private final Clock clock;

    public ProductService(ProductRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    public Flux<Product> findPage(long offset, int size) {
        return repository.findPage(offset, size);
    }

    public Mono<Product> findById(Long id) {
        return repository.findById(id)
                .switchIfEmpty(Mono.error(new ProductNotFoundException(id)));
    }

    public Mono<Product> findBySku(String sku) {
        return repository.findBySku(sku)
                .switchIfEmpty(Mono.error(new ProductNotFoundException(sku)));
    }

    public Flux<Product> search(String nameFragment) {
        return repository.findByNameContainingIgnoreCase(nameFragment);
    }

    public Flux<Product> lowStock(int threshold) {
        return repository.findByStockQuantityLessThan(threshold);
    }

    @Transactional
    public Mono<Product> create(ProductRequest request) {
        return repository.existsBySku(request.sku())
                .flatMap(exists -> {
                    if (Boolean.TRUE.equals(exists)) {
                        return Mono.<Product>error(new DuplicateSkuException(request.sku()));
                    }
                    LocalDateTime now = LocalDateTime.now(clock);
                    Product toSave = new Product(
                            null,
                            request.sku(),
                            request.name(),
                            request.description(),
                            request.price(),
                            request.stockQuantity(),
                            now,
                            now);
                    return repository.save(toSave);
                });
    }

    /**
     * PUT is a partial update: any null field in the request is left as-is on
     * the stored row. sku is immutable and never touched here.
     */
    @Transactional
    public Mono<Product> update(Long id, ProductUpdateRequest request) {
        return findById(id).flatMap(existing -> {
            Product merged = new Product(
                    existing.id(),
                    existing.sku(),
                    request.name() != null ? request.name() : existing.name(),
                    request.description() != null ? request.description() : existing.description(),
                    request.price() != null ? request.price() : existing.price(),
                    request.stockQuantity() != null ? request.stockQuantity() : existing.stockQuantity(),
                    existing.createdAt(),
                    LocalDateTime.now(clock));
            return repository.save(merged);
        });
    }

    @Transactional
    public Mono<Product> adjustStock(Long id, int delta) {
        return findById(id).flatMap(existing -> {
            int newQuantity = existing.stockQuantity() + delta;
            if (newQuantity < 0) {
                return Mono.<Product>error(new RequestValidationException(
                        "Adjustment of " + delta + " would take stock below zero (current: "
                                + existing.stockQuantity() + ")"));
            }
            Product updated = new Product(
                    existing.id(),
                    existing.sku(),
                    existing.name(),
                    existing.description(),
                    existing.price(),
                    newQuantity,
                    existing.createdAt(),
                    LocalDateTime.now(clock));
            return repository.save(updated);
        });
    }

    @Transactional
    public Mono<Void> delete(Long id) {
        return repository.existsById(id)
                .flatMap(exists -> {
                    if (Boolean.FALSE.equals(exists)) {
                        return Mono.error(new ProductNotFoundException(id));
                    }
                    return repository.deleteById(id);
                });
    }
}
