package com.example.demo.web;

import java.net.URI;
import java.util.Set;
import java.util.stream.Collectors;

import com.example.demo.domain.Product;
import com.example.demo.service.ProductService;
import com.example.demo.service.RequestValidationException;
import com.example.demo.web.dto.ProductRequest;
import com.example.demo.web.dto.ProductUpdateRequest;
import com.example.demo.web.dto.StockAdjustmentRequest;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;

import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;

import reactor.core.publisher.Mono;

/**
 * Functional routing puts handlers in charge of the work the router just
 * dispatched to. Unlike @RestController, nothing here runs @Valid for you —
 * each write handler validates explicitly before calling the service.
 */
@Component
public class ProductHandler {

    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 200;

    private final ProductService service;
    private final Validator validator;

    public ProductHandler(ProductService service, Validator validator) {
        this.service = service;
        this.validator = validator;
    }

    public Mono<ServerResponse> listProducts(ServerRequest request) {
        long offset = request.queryParam("offset").map(Long::parseLong).orElse(0L);
        int size = request.queryParam("size").map(Integer::parseInt).orElse(DEFAULT_PAGE_SIZE);
        int cappedSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);

        return ServerResponse.ok()
                .contentType(MediaType.APPLICATION_JSON)
                .body(service.findPage(offset, cappedSize), Product.class);
    }

    public Mono<ServerResponse> getById(ServerRequest request) {
        Long id = Long.valueOf(request.pathVariable("id"));
        return service.findById(id)
                .flatMap(product -> ServerResponse.ok().bodyValue(product));
    }

    public Mono<ServerResponse> getBySku(ServerRequest request) {
        String sku = request.pathVariable("sku");
        return service.findBySku(sku)
                .flatMap(product -> ServerResponse.ok().bodyValue(product));
    }

    public Mono<ServerResponse> search(ServerRequest request) {
        String q = request.queryParam("q").orElse("");
        return ServerResponse.ok()
                .contentType(MediaType.APPLICATION_JSON)
                .body(service.search(q), Product.class);
    }

    public Mono<ServerResponse> lowStock(ServerRequest request) {
        int threshold = request.queryParam("threshold").map(Integer::parseInt).orElse(10);
        return ServerResponse.ok()
                .contentType(MediaType.APPLICATION_JSON)
                .body(service.lowStock(threshold), Product.class);
    }

    public Mono<ServerResponse> create(ServerRequest request) {
        return request.bodyToMono(ProductRequest.class)
                .doOnNext(this::validate)
                .flatMap(service::create)
                .flatMap(saved -> ServerResponse
                        .created(URI.create("/api/products/" + saved.id()))
                        .bodyValue(saved));
    }

    public Mono<ServerResponse> update(ServerRequest request) {
        Long id = Long.valueOf(request.pathVariable("id"));
        return request.bodyToMono(ProductUpdateRequest.class)
                .doOnNext(this::validate)
                .flatMap(body -> service.update(id, body))
                .flatMap(updated -> ServerResponse.ok().bodyValue(updated));
    }

    public Mono<ServerResponse> adjustStock(ServerRequest request) {
        Long id = Long.valueOf(request.pathVariable("id"));
        return request.bodyToMono(StockAdjustmentRequest.class)
                .doOnNext(this::validate)
                .flatMap(body -> service.adjustStock(id, body.delta()))
                .flatMap(updated -> ServerResponse.ok().bodyValue(updated));
    }

    public Mono<ServerResponse> delete(ServerRequest request) {
        Long id = Long.valueOf(request.pathVariable("id"));
        return service.delete(id)
                .then(ServerResponse.noContent().build());
    }

    private <T> void validate(T body) {
        Set<ConstraintViolation<T>> violations = validator.validate(body);
        if (!violations.isEmpty()) {
            String message = violations.stream()
                    .map(v -> v.getPropertyPath() + ": " + v.getMessage())
                    .collect(Collectors.joining("; "));
            throw new RequestValidationException(message);
        }
    }
}
