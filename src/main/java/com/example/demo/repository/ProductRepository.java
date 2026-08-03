package com.example.demo.repository;

import com.example.demo.domain.Product;

import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface ProductRepository extends ReactiveCrudRepository<Product, Long> {

    Mono<Product> findBySku(String sku);

    Mono<Boolean> existsBySku(String sku);

    Flux<Product> findByNameContainingIgnoreCase(String fragment);

    Flux<Product> findByStockQuantityLessThan(Integer threshold);

    /**
     * T-SQL has no LIMIT — pagination is OFFSET ... FETCH NEXT ... ROWS ONLY,
     * and that clause is illegal without an ORDER BY, so one is always supplied
     * here (id ascending) rather than left to the caller.
     */
    @Query("""
            SELECT * FROM products
            ORDER BY id
            OFFSET :offset ROWS FETCH NEXT :size ROWS ONLY
            """)
    Flux<Product> findPage(@Param("offset") long offset, @Param("size") int size);
}
