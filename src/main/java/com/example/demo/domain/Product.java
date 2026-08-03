package com.example.demo.domain;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

/**
 * Maps to dbo.products. A plain record — Spring Data R2DBC binds rows to the
 * canonical constructor, no setters needed.
 *
 * Note on timestamps: r2dbc-mssql maps datetime2 -> LocalDateTime (there's no
 * native Instant converter), so we stay in LocalDateTime end to end and treat
 * it as UTC by convention. See ProductService for where these get stamped.
 */
@Table("products")
public record Product(

        @Id
        Long id,

        @Column("sku")
        String sku,

        @Column("name")
        String name,

        @Column("description")
        String description,

        @Column("price")
        BigDecimal price,

        @Column("stock_quantity")
        Integer stockQuantity,

        @Column("created_at")
        LocalDateTime createdAt,

        @Column("updated_at")
        LocalDateTime updatedAt
) {

    /** Returns a copy with a new id — used right after INSERT ... OUTPUT. */
    public Product withId(Long newId) {
        return new Product(newId, sku, name, description, price, stockQuantity, createdAt, updatedAt);
    }
}
