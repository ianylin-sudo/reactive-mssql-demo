package com.example.demo.web;

import java.net.URI;

import com.example.demo.service.DuplicateSkuException;
import com.example.demo.service.ProductNotFoundException;
import com.example.demo.service.RequestValidationException;
import tools.jackson.databind.ObjectMapper;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.support.WebExchangeBindException;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.ServerWebInputException;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;

import reactor.core.publisher.Mono;

/**
 * Functional endpoints don't get @ExceptionHandler / @ControllerAdvice, since
 * those are annotation-MVC concepts. This filter is the WebFlux equivalent:
 * it wraps the whole chain and turns known exceptions into RFC 9457
 * application/problem+json bodies instead of a generic 500.
 */
@Component
@Order(Ordered.LOWEST_PRECEDENCE)
public class ProblemDetailFilter implements WebFilter {

    private final ObjectMapper objectMapper;

    public ProblemDetailFilter(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        return chain.filter(exchange).onErrorResume(ex -> writeProblem(exchange, ex));
    }

    private Mono<Void> writeProblem(ServerWebExchange exchange, Throwable ex) {
        ProblemDetail problem = toProblemDetail(ex);
        problem.setInstance(URI.create(exchange.getRequest().getPath().value()));

        byte[] bytes;
        try {
            bytes = objectMapper.writeValueAsBytes(problem);
        } catch (Exception serializationFailure) {
            bytes = ("{\"title\":\"" + problem.getTitle() + "\"}").getBytes();
        }

        exchange.getResponse().setStatusCode(HttpStatus.valueOf(problem.getStatus()));
        exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_PROBLEM_JSON);
        return exchange.getResponse().writeWith(
                Mono.just(exchange.getResponse().bufferFactory().wrap(bytes)));
    }

    private ProblemDetail toProblemDetail(Throwable ex) {
        if (ex instanceof ProductNotFoundException) {
            return problem(HttpStatus.NOT_FOUND, "Product not found", ex.getMessage());
        }
        if (ex instanceof DuplicateSkuException) {
            return problem(HttpStatus.CONFLICT, "Duplicate SKU", ex.getMessage());
        }
        if (ex instanceof RequestValidationException
                || ex instanceof ServerWebInputException
                || ex instanceof WebExchangeBindException) {
            return problem(HttpStatus.BAD_REQUEST, "Validation failed", ex.getMessage());
        }
        // Deliberately generic — the underlying message can leak internals (SQL, stack frames).
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "Unexpected error",
                "Something went wrong processing this request.");
    }

    private ProblemDetail problem(HttpStatus status, String title, String detail) {
        ProblemDetail problem = ProblemDetail.forStatus(status);
        problem.setTitle(title);
        problem.setDetail(detail);
        return problem;
    }
}
