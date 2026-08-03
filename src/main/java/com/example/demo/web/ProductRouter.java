package com.example.demo.web;

import static org.springframework.web.reactive.function.server.RequestPredicates.DELETE;
import static org.springframework.web.reactive.function.server.RequestPredicates.GET;
import static org.springframework.web.reactive.function.server.RequestPredicates.PATCH;
import static org.springframework.web.reactive.function.server.RequestPredicates.POST;
import static org.springframework.web.reactive.function.server.RequestPredicates.PUT;
import static org.springframework.web.reactive.function.server.RequestPredicates.contentType;
import static org.springframework.web.reactive.function.server.RouterFunctions.route;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.ServerResponse;

@Configuration
public class ProductRouter {

    /**
     * Order matters: /{id} greedily matches a single path segment, so every
     * static or multi-segment route (search, low-stock, sku/{sku}, {id}/stock)
     * has to be declared before the bare /{id} routes or it never gets reached.
     */
    @Bean
    RouterFunction<ServerResponse> productRoutes(ProductHandler handler) {
        return route(GET("/api/products/search"), handler::search)
                .andRoute(GET("/api/products/low-stock"), handler::lowStock)
                .andRoute(GET("/api/products/sku/{sku}"), handler::getBySku)
                .andRoute(PATCH("/api/products/{id}/stock").and(contentType(MediaType.APPLICATION_JSON)),
                        handler::adjustStock)
                .andRoute(GET("/api/products/{id}"), handler::getById)
                .andRoute(GET("/api/products"), handler::listProducts)
                .andRoute(POST("/api/products").and(contentType(MediaType.APPLICATION_JSON)),
                        handler::create)
                .andRoute(PUT("/api/products/{id}").and(contentType(MediaType.APPLICATION_JSON)),
                        handler::update)
                .andRoute(DELETE("/api/products/{id}"), handler::delete);
    }
}
