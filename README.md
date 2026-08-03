# reactive-mssql-demo

A small reactive CRUD service (Spring WebFlux + Spring Data R2DBC + SQL Server) used to shake
out the R2DBC/MSSQL setup before building anything real on top of it.

## Quick start

Requires Docker, and a JDK 21 on your `PATH` (the Gradle wrapper handles the rest).

```bash
# 1. Start SQL Server 2022 and create the demo database
docker compose up -d

# 2. Wait for the init container to finish (a few seconds)
docker compose logs -f mssql-init

# 3. Run — the wrapper jar is committed, no local Gradle install needed
./gradlew bootRun
```

Then hit `http://localhost:8080/api/products`. `requests.http` has every endpoint if your IDE
supports it (IntelliJ HTTP Client, VS Code REST Client).

If `./gradlew` is missing (e.g. `gradle/wrapper/gradle-wrapper.jar` got excluded somehow),
regenerate it with a local Gradle install: `gradle wrapper --gradle-version 9.0`.

## Endpoints

| Method | Path | Notes |
| --- | --- | --- |
| `GET` | `/api/products?offset=0&size=20` | Paged via `OFFSET/FETCH` |
| `GET` | `/api/products/{id}` | |
| `GET` | `/api/products/sku/{sku}` | |
| `GET` | `/api/products/search?q=` | Name fragment, case-insensitive |
| `GET` | `/api/products/low-stock?threshold=10` | |
| `POST` | `/api/products` | `201` + `Location` |
| `PUT` | `/api/products/{id}` | Partial — null fields left alone |
| `PATCH` | `/api/products/{id}/stock` | `{"delta": -5}` |
| `DELETE` | `/api/products/{id}` | `204` |
| `GET` | `/actuator/health` | Includes the R2DBC connection check |

Errors come back as RFC 9457 `application/problem+json`.

## Layout

```
domain/Product.java            Entity — a record, mapped to dbo.products
repository/ProductRepository   R2dbcRepository: derived + @Query methods
service/ProductService         Business rules, @Transactional boundaries
web/ProductRouter              RouterFunction bean, route order matters here
web/ProductHandler             Handlers + explicit bean validation
web/ProblemDetailFilter        Exception -> ProblemDetail mapping
resources/schema.sql           Idempotent T-SQL, run at startup
```

## Things that will bite you

SQL-Server-and-R2DBC-specific traps this project already works around.

1. **`spring.sql.init` splits scripts on `;`.** An `IF ... BEGIN ... END` block containing
   semicolons gets torn in half. `schema.sql` uses the `IF <condition> <single statement>` form
   throughout to avoid this.

2. **`Instant` doesn't map cleanly.** The driver maps `datetime2` → `LocalDateTime` and
   `datetimeoffset` → `OffsetDateTime`. There's no native `Instant` mapping — the entity stays in
   `LocalDateTime`, stamped from an injected `Clock` (treated as UTC by convention).

3. **No `LIMIT` in T-SQL.** `OFFSET ... ROWS FETCH NEXT ... ROWS ONLY`, and it *requires* an
   `ORDER BY`. See `ProductRepository.findPage`.

4. **Timestamps aren't DB defaults.** Spring Data R2DBC includes every mapped property in the
   `INSERT`, so a null `createdAt` would overwrite a column default with `NULL`. The service sets
   it explicitly via the injected `Clock` instead — same reason the project skips
   `@EnableR2dbcAuditing`, one less layer doing something invisible.

5. **Functional endpoints skip `@Valid`.** WebFlux's functional routing model has no
   `@ControllerAdvice` / annotation-based validation, so `ProductHandler` validates request DTOs
   explicitly with an injected `jakarta.validation.Validator`, and `ProblemDetailFilter` (a
   `WebFilter`, the functional-routing equivalent of `@ControllerAdvice`) turns the resulting
   exceptions into `application/problem+json`.

6. **`nest()` needs relative inner paths, not repeated absolute ones.** `ProductRouter` used to
   wrap every route in `nest(GET("/api/products")..., route(GET("/api/products/search"), ...)...)`.
   `nest()` strips the *matched* portion of the path before evaluating the inner router, so once the
   outer predicate consumed the literal `/api/products`, the inner absolute paths never matched
   anything and every request 500'd. Fixed by dropping `nest()` in favor of a flat
   `route(...).andRoute(...)` chain with the absolute paths that were already there. If you
   reintroduce `nest()`, give inner routes paths relative to the nest point (`GET("")`,
   `GET("/search")`, `GET("/{id}")`, ...), not the full prefix again.

7. **Spring Boot 4 defaults to Jackson 3.** Its classes moved from `com.fasterxml.jackson.databind`
   to `tools.jackson.databind` (`jackson-annotations` is the one holdout still on `com.fasterxml`).
   `ProblemDetailFilter` injects `tools.jackson.databind.ObjectMapper` for this reason — importing
   the old Jackson 2 package won't even compile, since it's off the classpath.

8. **`r2dbc-mssql:1.0.4.RELEASE` (the version Spring Boot 4.1's BOM pins) can't talk to a
   self-signed dev cert on JDK 21+.** Its `TrustAllTrustManager` implements the legacy
   `X509TrustManager`, and JDK 21 wraps that in an additional hostname-identity check that fails
   with `SSLHandshakeException: Hostname or IP address is undefined` — even with
   `trustServerCertificate=true` set, since that flag never reaches the JDK's wrapper. `build.gradle`
   pins `io.r2dbc:r2dbc-mssql:1.0.5.RELEASE` instead, whose `TrustAllTrustManager` implements
   `X509ExtendedTrustManager` and sidesteps the wrapper entirely. The R2DBC URL also carries
   `?trustServerCertificate=true` for the (correct, if now redundant per the above) reason that a
   local dev SQL Server's cert isn't otherwise trusted.

9. **The `mssql-tools18` Docker image doesn't exist as a standalone pull.** `docker-compose.yml`
   originally pointed `mssql-init` at `mcr.microsoft.com/mssql-tools18:latest`, which 404s. The
   `mcr.microsoft.com/mssql/server:2022-latest` image already ships `mssql-tools18` at
   `/opt/mssql-tools18/bin/sqlcmd` (matching the healthcheck's path), so `mssql-init` now reuses that
   same image instead.
