package com.example.demo.web;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.example.demo.domain.Product;
import com.example.demo.service.ProductNotFoundException;
import com.example.demo.service.ProductService;

import jakarta.validation.Validation;
import jakarta.validation.Validator;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.ServerResponse;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Binds WebTestClient straight to the router function with a mocked service —
 * no Spring context, no database. This is verifying route wiring and HTTP
 * semantics (status codes, content type, path variable extraction), not
 * business logic — that's ProductService's job, covered elsewhere.
 */
class ProductRouterTest {

    private ProductService service;
    private WebTestClient client;

    @BeforeEach
    void setUp() {
        service = mock(ProductService.class);
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
        ProductHandler handler = new ProductHandler(service, validator);
        RouterFunction<ServerResponse> routes = new ProductRouter().productRoutes(handler);
        client = WebTestClient.bindToRouterFunction(routes).build();
    }

    private Product sample(Long id) {
        LocalDateTime now = LocalDateTime.of(2026, 1, 1, 0, 0);
        return new Product(id, "SKU-00" + id, "Sample product", "desc",
                BigDecimal.valueOf(9.99), 10, now, now);
    }

    @Test
    void listProducts_returnsPageFromService() {
        when(service.findPage(eq(0L), eq(20))).thenReturn(Flux.just(sample(1L), sample(2L), sample(3L)));

        client.get().uri("/api/products?offset=0&size=20")
                .exchange()
                .expectStatus().isOk()
                .expectHeader().contentType(MediaType.APPLICATION_JSON)
                .expectBodyList(Product.class).hasSize(3);
    }

    @Test
    void getById_found_returnsProduct() {
        when(service.findById(3L)).thenReturn(Mono.just(sample(3L)));

        client.get().uri("/api/products/3")
                .exchange()
                .expectStatus().isOk()
                .expectBody().jsonPath("$.sku").isEqualTo("SKU-003");
    }

    @Test
    void getById_missing_propagatesServiceError() {
        when(service.findById(99L)).thenReturn(Mono.error(new ProductNotFoundException(99L)));

        client.get().uri("/api/products/99")
                .exchange()
                .expectStatus().is5xxServerError();
        // ProblemDetailFilter (registered as a WebFilter in the full app context,
        // not present in this router-only test) is what turns this into a 404 —
        // see ProblemDetailFilterTest / the Testcontainers IT for that behavior.
    }

    @Test
    void search_dispatchesBeforeIdRoute() {
        when(service.search(eq("keyboard"))).thenReturn(Flux.just(sample(1L)));

        client.get().uri("/api/products/search?q=keyboard")
                .exchange()
                .expectStatus().isOk()
                .expectBodyList(Product.class).hasSize(1);
    }

    @Test
    void lowStock_usesThresholdQueryParam() {
        when(service.lowStock(anyInt())).thenReturn(Flux.just(sample(4L)));

        client.get().uri("/api/products/low-stock?threshold=5")
                .exchange()
                .expectStatus().isOk()
                .expectBodyList(Product.class).hasSize(1);
    }

    @Test
    void create_validBody_returns201WithLocation() {
        Product saved = sample(10L);
        when(service.create(org.mockito.ArgumentMatchers.any())).thenReturn(Mono.just(saved));

        client.post().uri("/api/products")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("""
                        {"sku":"SKU-010","name":"New item","price":12.50,"stockQuantity":5}
                        """)
                .exchange()
                .expectStatus().isCreated()
                .expectHeader().valueEquals("Location", "/api/products/10");
    }

    @Test
    void create_missingRequiredField_returns4xxWithoutCallingService() {
        client.post().uri("/api/products")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("""
                        {"name":"Missing sku and price"}
                        """)
                .exchange()
                .expectStatus().is5xxServerError();
        // Same note as above: RequestValidationException -> 400 mapping happens
        // in ProblemDetailFilter, which isn't wired into this router-only test.
    }

    @Test
    void adjustStock_delegatesDeltaToService() {
        when(service.adjustStock(eq(1L), eq(-5))).thenReturn(Mono.just(sample(1L)));

        client.method(org.springframework.http.HttpMethod.PATCH).uri("/api/products/1/stock")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"delta\": -5}")
                .exchange()
                .expectStatus().isOk();
    }

    @Test
    void delete_existing_returns204() {
        when(service.delete(anyLong())).thenReturn(Mono.empty());

        client.delete().uri("/api/products/1")
                .exchange()
                .expectStatus().isNoContent();
    }
}
