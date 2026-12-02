# Inventory and orders (demo)
Branch: `feat/inventory-orders` (stacked on `feat/password-recovery`) · Delivery: ask-on-risk · Runner: `./gradlew test` (JUnit 5, Testcontainers PostgreSQL)
Rules: no commit without user confirmation; Gentle AI review at most once or twice per phase; standard Spring layers (controller, spec, service, repository, entity, dto, mapper, exception, config); entities are pure column mappings with wrapper types; MapStruct; `@RequiredArgsConstructor`; `this.` for own members.

## Specs
- S1 "en inventario se regiostran productos y stock en almacen" → `POST /api/inventory/products {sku, name, price}` registers a product with stock 0 (SKU unique); `GET /api/inventory/products` and `GET /api/inventory/products/{id}`; `POST /api/inventory/products/{id}/stock-entries {quantity}` adds stock to the warehouse. Assumption: a single warehouse, so stock is a column of the product. Approved decisions (L5): SKU stored trimmed and in upper case, duplicates rejected by the UNIQUE constraint (`409`); price > 0 with at most 2 decimals; stock entry 1..1,000,000 applied with one atomic UPDATE; `201` with the product in the body (no `Location`, L7) on creation; no stock movement history.
- S2 "en ordenes, sus pedidos que son n productos y van descontando stock en almacen" → `POST /api/orders {items: [{productId, quantity}]}` creates an order with n lines; `GET /api/orders` and `GET /api/orders/{id}`. Each line keeps the unit price at the time of the order.
- S3 "2" (events instead of a synchronous call) → the order is created `PENDING` and answered `202`; an event asks inventory to reserve the stock of every line, all or nothing; inventory answers with an event, and the order becomes `CONFIRMED` (with unit prices and total) or `REJECTED` (with the reason, e.g. insufficient stock or unknown product). Events go through the Spring Modulith event publication registry (JPA), so a crash after commit does not lose them. Event types live in `inventory`, so `order` depends on `inventory` and never the other way round.
- S4 "esto es un demo nomas" → out of scope: cancelling orders / returning stock, editing or deleting products, pagination.
- S5 Errors: RFC 9457 + `code`, e.g. `INVENTORY_PRODUCT_NOT_FOUND`, `INVENTORY_DUPLICATE_SKU`, `ORDER_NOT_FOUND`.

## Tasks
- [x] T1 S1,S5 inventory: products + stock entries + tests — inline (Risk: none) — commit "feat(inventory): add product registration and warehouse stock entries"
- [ ] T2 S2,S3,S5 orders with event-driven stock reservation (Spring Modulith events, JPA registry) + tests — inline (Risk: items 4, 5)

## Log
- L1 (2026-12-01) "en inventario se regiostran productos y stock en almacen, en ordenes, sus pedidos que son n productos y van descontando stock en almacen, esto es un demo nomas"
- L2 (2026-12-01) Proposal: synchronous call (recommended) vs Spring Modulith events. User: "2".
- L3 Spring Modulith is not a dependency yet; Boot 4.2.0 pairs with Spring Modulith 2.2.0 (BOM). Engram mirror pending: the memory hook reports the host session ended.
- L4 (2026-12-01) User: "ahm iniciemos con planificar, no directo a implementrar" → plan presented (tables, endpoints, event flow, T1-T3). User: "procede a planear t1".
- L5 (2026-12-01) T1 plan with decisions (SKU normalization, price > 0, atomic stock UPDATE). User: "proede con t1". RED: ProductsTest 6/6 failing (no table/endpoints). Found: business modules were compiled without `-parameters` (the Boot plugin only sets it on the root), so `@PathVariable Long id` failed → added to `java-conventions`. GREEN: `./gradlew test` 70/70 (ProductsTest 7).

- L6 (2026-12-01) User: errors as direct exceptions ("si procede") → inventory exceptions extend `ErrorResponseException` (no enum/handler; auth unchanged, it lives in the password-recovery PR chain). Every endpoint returns `ResponseEntity<...>`. User: "no quitemos eso, este es un backend que va a consumir un web como angular" → keep `201` + relative `Location`. For the security phase: CORS must send `Access-Control-Expose-Headers: Location`, or Angular cannot read it cross-origin. GREEN: ProductsTest 7/7.
- L7 (2026-12-01) User: "quitemos eso, este es un backend que va a consumir un web como angular" (supersedes L6) → creation answers `201` with the product in the body and no `Location`; the client uses the `id`. The CORS note in L6 no longer applies. GREEN: ProductsTest 7/7.
