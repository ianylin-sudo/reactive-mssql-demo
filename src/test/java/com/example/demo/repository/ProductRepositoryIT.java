package com.example.demo.repository;

import java.math.BigDecimal;

import com.example.demo.domain.Product;
import com.example.demo.service.DuplicateSkuException;
import com.example.demo.service.ProductService;
import com.example.demo.service.RequestValidationException;
import com.example.demo.web.dto.ProductRequest;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MSSQLServerContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import reactor.test.StepVerifier;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Runs against a real SQL Server, not H2 in compatibility mode. That matters
 * here specifically because r2dbc-mssql has type-coverage gaps (xml,
 * sql_variant, geography, TVPs) that an emulated dialect will happily let you
 * write tests against and then fail against in production. schema.sql runs
 * automatically on context start via spring.sql.init, so the container comes
 * up with dbo.products already created and seeded.
 */
@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
class ProductRepositoryIT {

    @Container
    static MSSQLServerContainer<?> mssql = new MSSQLServerContainer<>(
            DockerImageName.parse("mcr.microsoft.com/mssql/server:2022-latest"))
            .acceptLicense();

    @DynamicPropertySource
    static void r2dbcProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.r2dbc.url", () ->
                "r2dbc:mssql://" + mssql.getHost() + ":" + mssql.getFirstMappedPort() + "/master");
        registry.add("spring.r2dbc.username", mssql::getUsername);
        registry.add("spring.r2dbc.password", mssql::getPassword);
    }

    @Autowired
    private ProductRepository repository;

    @Autowired
    private ProductService service;

    @BeforeEach
    void cleanTable() {
        repository.deleteAll().block();
    }

    private Product newProduct(String sku, int stock) {
        java.time.LocalDateTime now = java.time.LocalDateTime.now();
        return new Product(null, sku, "Test product " + sku, "desc",
                BigDecimal.valueOf(19.99), stock, now, now);
    }

    @Test
    void save_and_findById_roundTrip() {
        Product saved = repository.save(newProduct("SKU-IT-1", 10)).block();

        assertThat(saved).isNotNull();
        assertThat(saved.id()).isNotNull();

        StepVerifier.create(repository.findById(saved.id()))
                .assertNext(found -> assertThat(found.sku()).isEqualTo("SKU-IT-1"))
                .verifyComplete();
    }

    @Test
    void findBySku_matchesInsertedRow() {
        repository.save(newProduct("SKU-IT-2", 5)).block();

        StepVerifier.create(repository.findBySku("SKU-IT-2"))
                .assertNext(found -> assertThat(found.stockQuantity()).isEqualTo(5))
                .verifyComplete();
    }

    @Test
    void findPage_ordersByIdAndRespectsSize() {
        repository.save(newProduct("SKU-IT-3", 1)).block();
        repository.save(newProduct("SKU-IT-4", 1)).block();
        repository.save(newProduct("SKU-IT-5", 1)).block();

        StepVerifier.create(repository.findPage(0, 2))
                .expectNextCount(2)
                .verifyComplete();
    }

    @Test
    void findByStockQuantityLessThan_returnsOnlyLowStockRows() {
        repository.save(newProduct("SKU-IT-6", 2)).block();
        repository.save(newProduct("SKU-IT-7", 100)).block();

        StepVerifier.create(repository.findByStockQuantityLessThan(10))
                .assertNext(found -> assertThat(found.sku()).isEqualTo("SKU-IT-6"))
                .verifyComplete();
    }

    @Test
    void service_create_duplicateSku_throwsDuplicateSkuException() {
        ProductRequest request = new ProductRequest("SKU-IT-8", "First", null, BigDecimal.TEN, 1);
        service.create(request).block();

        StepVerifier.create(service.create(request))
                .expectError(DuplicateSkuException.class)
                .verify();
    }

    @Test
    void service_adjustStock_belowZero_throwsRequestValidationException() {
        Product saved = service.create(
                new ProductRequest("SKU-IT-9", "Low stock item", null, BigDecimal.ONE, 3)).block();

        StepVerifier.create(service.adjustStock(saved.id(), -10))
                .expectError(RequestValidationException.class)
                .verify();
    }
}
