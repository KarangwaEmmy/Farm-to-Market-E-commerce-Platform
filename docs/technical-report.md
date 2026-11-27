# Farm-to-Market Platform — Technical Report

**Course:** Web Services and Service-Oriented Architecture
**Project:** Final examination build — agricultural e-commerce backend
**Student:** _fill in_
**Date:** November 2026

---

## Abstract

This report documents the design and implementation of a Farm-to-Market e-commerce backend for the
Rwandan agricultural sector. The system lets verified farmers publish graded produce with quantity-tiered
prices and live stock, and lets buyers purchase from several farmers in a single checkout. Each farmer
receives an independent supplier order that is confirmed, prepared, shipped and delivered, while
transactional stock reservations guarantee that the same produce is never sold twice.

The solution is a modular monolith built with Spring Boot 3.3.5 (Java 17), PostgreSQL 16 and Flyway,
exposing a DTO-only REST API under `/api/v1`. Security uses stateless JWT access tokens, rotating opaque
refresh tokens (hashed at rest) and database-driven role-based access control with nineteen permissions.
The implementation covers authentication, users, farmers, farms, products, categories, listings and
tiered pricing, inventory and reservations, buyers, carts, multi-seller orders and fulfilment, with
shipment, notification and audit records written by the workflows. Payments were explicitly excluded
from this iteration by instruction; the order model nevertheless captures immutable monetary snapshots
so a payment module can be added later without a schema rewrite.

The result is verified by twelve unit tests (tier boundaries, reservation and overselling logic) and five
PostgreSQL-backed integration tests that exercise registration, authentication, role enforcement, refresh
token rotation and the complete checkout-to-delivery workflow.

---

## 1. Introduction

### 1.1 Context

Smallholder farmers in Rwanda often depend on intermediaries who capture a large share of the final
price. A direct marketplace can improve farm-gate prices and give buyers traceable, graded produce. The
value of such a platform, however, depends on three things working reliably together:

1. **Trust** — buyers must know that farmers are verified and that listings are moderated.
2. **Availability accuracy** — produce is perishable and finite; overselling destroys trust.
3. **Operational clarity** — an order may span several farms, each with its own harvest and transport
   schedule.

This project implements the web-service layer that supports those three requirements.

### 1.2 Objectives

| # | Objective | Outcome |
| --- | --- | --- |
| O1 | Secure, self-service onboarding with admin verification | Implemented (`auth`, `farmer` modules) |
| O2 | A moderated catalogue with meaningful, non-CRUD workflows | Listing lifecycle + tiered pricing + price history |
| O3 | Correct stock accounting under concurrency | Pessimistic-lock reservations and movement ledger |
| O4 | Multi-seller purchasing with independent fulfilment | Parent order + supplier orders + derived status |
| O5 | Course-required quality attributes | DTO-only API, RBAC, audit, OpenAPI, tests, documentation |

### 1.3 Scope

In scope: authentication and identity, users and RBAC, farmer verification, farms and crops, product
catalogue and categories, listings and moderation, tiered pricing, inventory and reservations, buyer
profiles, shopping cart, checkout and multi-seller order fulfilment (shipments are created by the
shipping step), seed data, documentation and API tests. Audit records and notifications are written by
the workflows and kept internally; they are not exposed as REST endpoints in this submission.

Out of scope (by explicit instruction): payment capture, refunds, settlement and reconciliation. Email
delivery, file uploads, real-time tracking and analytics dashboards are also excluded.

---

## 2. Requirements

### 2.1 Functional requirements

| ID | Requirement |
| --- | --- |
| FR-01 | Users register as farmers or buyers and authenticate with email and password |
| FR-02 | Access tokens are short-lived; refresh tokens rotate and are revocable |
| FR-03 | Administrators approve or reject farmer verification with a reason |
| FR-04 | Approved farmers manage farms, crops and listings |
| FR-05 | Administrators moderate listings; only approved, unexpired listings are public |
| FR-06 | Listing prices may be defined as quantity tiers; quantity must respect min/max |
| FR-07 | Stock is tracked per listing with reservations that prevent overselling |
| FR-08 | Buyers maintain a cart with live prices and validity feedback |
| FR-09 | Checkout splits a cart by farmer and computes totals, VAT and delivery fees |
| FR-10 | Farmers confirm, prepare, ship or reject their supplier orders |
| FR-11 | Shipping creates a shipment with tracking events; delivery finalises stock |
| FR-12 | Buyers may cancel an order only while all supplier orders are unconfirmed |
| FR-13 | Administrators manage users and the catalogue; each role sees only the resources it owns |
| FR-14 | Security-relevant actions are audited and workflows record notifications |
| FR-15 | The API is documented with OpenAPI and a Postman collection |

### 2.2 Non-functional requirements

| ID | Requirement | Approach |
| --- | --- | --- |
| NFR-01 | Consistency under concurrency | Transactions + row-level locks; no overselling |
| NFR-02 | Security | BCrypt, JWT, hashed refresh tokens, RBAC, ownership checks, no stack traces |
| NFR-03 | Maintainability | Feature packages, DTO boundaries, services own business rules |
| NFR-04 | Observability | Structured logs, audit trail, health endpoint |
| NFR-05 | Testability | Explicit actor IDs, PostgreSQL integration tests, deterministic seeder |
| NFR-06 | Portability | Local PostgreSQL service; configuration through environment variables |

---

## 3. Methodology

The work followed an incremental, feature-sliced approach:

1. **Schema first** — model the domain in SQL (V1) and seed reference data (V2). Constraints encode
   business invariants early (`CHECK` status values, unique idempotency keys, foreign keys).
2. **Security kernel** — implement identity, JWT, refresh rotation and RBAC before any business module,
   so every later endpoint starts from an authenticated, authorised context.
3. **Vertical slices** — each module delivered end to end (entity → repository → DTO → service →
   controller → tests): farmers, farms, catalogue, listings, inventory, cart, orders, fulfilment.
4. **Hardening** — global exception envelope, validation, auditing and notifications recorded internally.
5. **Verification** — unit tests for pricing and reservations, integration tests for the full workflow,
   live smoke tests against PostgreSQL and Swagger.

Flyway plus `ddl-auto: validate` was used deliberately: schema drift fails fast at startup, which is
preferable to silent entity/schema mismatch during a demo.

---

## 4. Architecture

### 4.1 Style

A modular monolith was chosen over microservices. The exam scope is a single team and a single deployment;
distributed transactions across inventory and orders would add complexity without grading benefit. The
package structure keeps module boundaries explicit, and cross-module calls go through services, so a
future extraction would be mechanical.

```mermaid
flowchart TB
    Client[REST client] --> Security[JWT filter → SecurityContext]
    Security --> Controllers
    Controllers --> Services
    Services --> Repositories
    Repositories --> DB[(PostgreSQL)]
    Services --> Cross[PricingService · InventoryService · NotificationService · AuditService]
    Flyway[Flyway] --> DB
```

Full diagrams: [architecture.md](architecture.md).

### 4.2 Key architectural decisions

| Decision | Rationale | Trade-off |
| --- | --- | --- |
| Services receive actor IDs | Ownership rules testable without SecurityContext; explicit trust boundary | Controllers must resolve principal consistently (`CurrentUser`) |
| DB-driven RBAC | Permissions can evolve without code changes; aligns with the rubric | Slightly more joins on login |
| Reservation model | Stock is held while an order awaits farmer confirmation | More states to manage |
| Derived parent order status | One source of truth (supplier orders); no divergent states | Recomputation on each transition |
| Immutable order snapshots | Historical orders survive listing edits/deletions | Some duplication of product data |
| Opaque refresh tokens | Rotation and revocation are simple and auditable | Requires a DB lookup per refresh |

### 4.3 Transaction boundaries

- Checkout is a single transaction: order rows, supplier orders, items, reservations, cart clearing,
  status history, audit and notifications commit or roll back together.
- Reservation methods use `Propagation.MANDATORY` to prevent accidental use outside a transaction.
- Inventory rows are locked in ascending listing-id order during checkout and release/confirm paths,
  eliminating deadlock cycles between concurrent carts.

---

## 5. Data model

The schema contains 37 tables across six groups: identity/access, farmers/farms, catalogue, listings and
inventory, commerce/fulfilment, and platform services. The ERD overview and enum reference are in
[database-design.md](database-design.md). Highlights:

- **Identity:** `users`, `roles`, `permissions`, `role_permissions`, `user_roles`,
  `refresh_tokens`, `password_reset_tokens`, `email_verification_tokens`, `login_history`, `audit_logs`.
- **Producers:** `farmer_profiles`, `farms`, `crops`, `crop_varieties`, `farm_crops`.
- **Catalogue:** `product_categories` (self-referencing), `products`, `measurement_units`,
  `product_grades`, `currencies`.
- **Offer:** `product_listings`, `listing_price_tiers`, `price_history`, `inventory`,
  `inventory_movements`, `inventory_reservations`.
- **Commerce:** `shopping_carts`, `cart_items`, `orders`, `supplier_orders`, `order_items`,
  `order_status_history`, `shipments`, `shipment_tracking_events`, `buyer_profiles`.
- **Platform:** `notifications`.

Design choices worth defending:

1. **`public_id UUID` on externally exposed aggregates** — sequential IDs remain internal, preventing
   enumeration and coupling.
2. **CHECK constraints for enums** — invalid statuses are rejected by the database, not only by Java.
3. **Order snapshots** — `order_items` stores product name, farm name, unit code and unit price at
   checkout; deleting or renaming a listing cannot rewrite history.
4. **Reservation ledger** — `inventory_reservations` links each order item to the stock row, with a
   lifecycle (`ACTIVE → RELEASED | CONFIRMED`). Stock reconciliation is possible from data alone.
5. **Unique idempotency key** — client retries cannot create duplicate orders.
6. **One shipment per supplier order** — enforced by a unique foreign key, matching real logistics.

---

## 6. Security design

- **Password storage:** BCrypt with per-user salts.
- **Access tokens:** HS256 JWTs, 15-minute lifetime, claims `sub`, `uid`, `roles`, `permissions`.
  The filter validates signature and expiry and builds an immutable `UserPrincipal`.
- **Refresh tokens:** 256-bit random opaque values, stored as SHA-256 hashes with expiry and revocation.
  Every refresh rotates the token; reusing a rotated token returns `401` (covered by an integration test).
- **Session model:** stateless; logout revokes the refresh token, so access tokens expire naturally.
- **Authorisation:** two layers.
  - Coarse: `@PreAuthorize` with authorities such as `LISTING_MANAGE`, `FARMER_ORDER_MANAGE`,
    `REPORT_ADMIN`, plus `hasRole('ADMIN')` where the admin has no domain permission by design.
  - Fine: services verify ownership (farmer owns listing/order; buyer owns cart/order).
- **Data exposure:** controllers return DTOs only; entities are never serialised. Error responses hide
  stack traces and exception messages (`server.error.include-*: never`).
- **Validation:** Jakarta Bean Validation on all request DTOs; business rules raise typed exceptions
  mapped to `400`, `403`, `404`, `409`.
- **Auditing:** login history plus an audit log for user status changes, verification decisions,
  listing moderation, order placement and stock adjustments.

Security tests verify that unauthenticated order access returns `401`, a buyer calling a farmer endpoint
receives `403`, a farmer cannot moderate listings, and one farmer cannot read another farmer's inventory.

---

## 7. Business workflows

### 7.1 Listing moderation and pricing

Farmers create listings in `DRAFT` or submit them as `PENDING_APPROVAL`. Administrators approve or reject
(with reason). Editing an approved listing returns it to moderation. Public search
shows only approved, unexpired listings, supports category (including descendants), district, text and
organic filters, and sorts by price, popularity, harvest date or recency with featured listings first.

Tiered pricing is validated on write: tiers must be sorted, non-overlapping, and only the final tier may
be open-ended. Pricing resolution at cart and checkout therefore has a single interpretation. Price
changes append a `price_history` row.

### 7.2 Reservation-based inventory

Stock is expressed as `quantityOnHand` and `quantityReserved`. Available stock is the difference.
Checkout reserves each line under a pessimistic write lock; cancellation or rejection releases it;
delivery confirms it, decreasing both counters and increasing the listing's `soldQuantity`. Every change
writes a movement (`HARVEST`, `ADJUSTMENT`, `RESERVATION`, `RELEASE`, `SALE`) with a reference to the
causing order item where applicable. Manual adjustments are rejected if they would push on-hand below
the currently reserved quantity.

This design avoids two common failure modes: decrementing stock at checkout (which hides unsold stock
until cancellation) and optimistic retries (which oversell under load).

### 7.3 Multi-seller checkout

The cart is grouped by farmer at checkout. The service:

1. validates each listing is approved and unexpired, and resolves the tier price;
2. computes the subtotal, VAT (18%), delivery fee (1,500 RWF, waived at 50,000 RWF) and total;
3. creates the parent order, one supplier order per farmer and item snapshots;
4. locks and reserves stock in deterministic order;
5. clears the cart and records history, audit entries and notifications.

The parent status is derived after every supplier transition: any active supplier → `PROCESSING`, all
delivered → `COMPLETED`, all terminal with some rejected/cancelled → `PARTIALLY_FULFILLED`, all
cancelled/rejected → `CANCELLED`, otherwise `PLACED`.

### 7.4 Fulfilment

Farmers act only on their own supplier orders. Legal transitions are enforced
(`PENDING_CONFIRMATION → CONFIRMED → PREPARING → SHIPPED → DELIVERED`, with rejection from the first
three states). Shipping creates a shipment with a tracking number and an initial tracking event; delivery
confirms reservations and marks the shipment delivered. Buyers can cancel only while every supplier order
is still unconfirmed, releasing reservations atomically. Each transition notifies the counterparty and is
recorded in `order_status_history`.

---

## 8. Implementation highlights

| Concern | Implementation |
| --- | --- |
| Standard envelope | `ApiResponse<T>` + `ApiResponseAdvice`; errors through `GlobalExceptionHandler` |
| Pagination | `PageResponse<T>` with stable sort validation |
| Identity resolution | `CurrentUser` reads `UserPrincipal` from the context; services get IDs |
| Money | `BigDecimal`, 2-decimal rounding, explicit `RWF` default |
| Time | UTC storage; ISO-8601 instants in JSON |
| Messaging | Transactional notification inserts; no broker required at this scale |
| Rate of change | Listing edit → moderation; order totals frozen at checkout |
| Demo readiness | `DemoDataSeeder` seeds accounts, catalogue and a live order when enabled and the DB is empty |

Notable implementation details:

- **JPQL constructor projection** for marketplace search selects exactly the 21 fields in
  `ListingSummaryResponse`, avoiding N+1 loads for public browsing.
- **Deterministic lock ordering** — order items are sorted by listing ID before reserving, releasing or
  confirming stock, so two concurrent multi-item carts cannot deadlock.
- **Idempotent checkout** — a repeated request with the same key returns the existing order rather than
  charging stock twice.
- **Strict state machine** — illegal supplier transitions raise `409 Conflict`; terminal states cannot
  be reopened.

---

## 9. Testing and verification

### 9.1 Strategy

- **Unit tests (12):** pure logic with Mockito, no database.
  - `PricingServiceTest` (7): lower/upper tier boundaries, open-ended tier, base-price fallback,
    min/max enforcement, non-positive quantities.
  - `InventoryServiceTest` (5): reservation creation with movement, overselling rejection when
    reservations consume stock, release restores availability, sale confirmation decrements both
    counters, physical-stock shortfall rejection.
- **Integration tests (5):** `@SpringBootTest` + MockMvc against PostgreSQL test database, demo seed.
  1. Public marketplace search returns at least six approved listings.
  2. Unauthenticated order access is `401`; buyer on farmer endpoint is `403`; farmer cannot moderate.
  3. Refresh tokens rotate; reusing the previous refresh token is rejected.
  4. Buyer checks out, farmer confirms → prepares → ships (tracking number) → delivers; parent order
     becomes `COMPLETED`; on-hand stock decreases by the ordered quantity.
  5. Cross-farmer inventory access is forbidden while the owner can read it.
- **Manual verification:** application started against PostgreSQL, Flyway migrated V1–V3, Hibernate
  validated, demo seeder created users/catalogue/order, login and marketplace/order endpoints returned
  expected envelopes, Swagger/OpenAPI returned `200`, and unauthenticated requests returned `401`.

### 9.2 Results

```
PricingServiceTest        7 tests, 0 failures
InventoryServiceTest      5 tests, 0 failures
FarmToMarketIntegrationTest 5 tests, 0 failures (PostgreSQL)
Total                    17 tests, 0 failures
```

Representative live checks (November 26, 2026):

| Check | Result |
| --- | --- |
| `POST /auth/login` buyer | `200`, token, role `BUYER` |
| `GET /listings?size=3` | `200`, 6 approved listings |
| `GET /orders` with token | `200`, seeded order `PROCESSING`, total `375,240 RWF` |
| `GET /orders` without token | `401` |
| `GET /v3/api-docs` | `200` |
| Seeded checkout | 2 supplier orders, reservations created |

### 9.3 Defects found and resolved during verification

| Defect | Root cause | Resolution |
| --- | --- | --- |
| App started against the wrong database | A native PostgreSQL service also listened on port 5432 | Used an explicit `DB_URL` during development; the submitted build targets the native service on 5432 |
| V3 migration failed | `supplier_orders.created_at` already existed in V1 | Made V3 idempotent, only adding `orders.created_at` |
| Hibernate validation failure | `CHAR(3)` columns mapped as `VARCHAR` | Mapped currency fields with `@JdbcTypeCode(SqlTypes.CHAR)` |
| Test expectation mismatch | `BigDecimal` scale differences (`30` vs `30.000`) | Switched to `compareTo` assertions |

These are documented because they illustrate a realistic schema-first development loop: the database is
the contract, and both Flyway and Hibernate validation surfaced mismatches before the demo.

---

## 10. Demonstration script

1. Ensure the local PostgreSQL service is running and the database exists (README §4); `mvn spring-boot:run`; open Swagger UI.
2. Log in as buyer → browse listings → price quote for 120 KG shows the second tier.
3. Add 120 KG tomatoes and 60 KG potatoes to the cart (two farmers) → checkout.
4. Show the parent order (`PROCESSING`) with two supplier orders and stock reservations.
5. Log in as Eric → confirm and prepare his supplier order → ship (tracking number) → deliver.
6. Refresh the buyer's order: status reflects Eric's delivery; Alice's supplier order still pending.
7. Log in as admin → approve a pending farmer, moderate a listing, list users.
8. Attempt a farmer request with a buyer token to demonstrate `403`; omit the token to show `401`.

---

## 11. Challenges and lessons

1. **Schema/entity drift.** `ddl-auto: validate` plus Flyway was strict but valuable; it exposed type
   mismatches (`CHAR` vs `VARCHAR`) that a permissive setup would have hidden until runtime.
2. **Concurrency correctness.** Optimistic locking is easy to write and hard to reason about under
   contention. Pessimistic locks ordered by listing ID gave a simple, demonstrable guarantee.
3. **Status explosion.** Modelling statuses on both parent and supplier orders risks divergence; deriving
   the parent status from children kept one source of truth.
4. **Environment reality.** A native PostgreSQL and an unrelated process on port 8080 forced explicit port
   configuration. Keeping every connection detail in environment variables made the switch painless.
5. **Testing time.** Starting a Spring context against PostgreSQL takes tens of seconds; the unit tests
   cover the tricky invariants so the slower integration suite can focus on workflow correctness.

---

## 12. Limitations and future work

- **Payments** were excluded; next step: payment intents per supplier order, webhook-driven status,
  idempotent capture, refunds on rejection, ledger and payout batches.
- **Notifications** are in-app rows; SMTP/SMS gateways and retry queues would be added for production.
- **Search** uses SQL filters; a dedicated index (PostgreSQL full-text or OpenSearch) would improve
  relevance and faceting at scale.
- **Images** are URLs; object storage with signed uploads is the natural extension.
- **Rate limiting and abuse protection** are not implemented.
- **Java 17** is used because the build environment only provides JDK 17; no 21-only features are required.
- **Observability** stops at logs, audit and health; metrics/tracing would follow with Micrometer.

---

## 13. Conclusion

The project delivers a coherent, secure and demonstrably correct backend for agricultural commerce:
farmers are verified, listings are moderated and tier-priced, stock cannot be oversold, carts become
multi-seller orders, and each farmer fulfils independently while buyers see a single derived status.
Seventeen automated tests plus live verification against PostgreSQL and Swagger confirm the core
workflows. The modular structure and immutable order snapshots leave clear seams for the excluded payment
module and for future operational features.

---

## Appendix A — API surface

See [README §6](../README.md#6-api-overview) for the endpoint table and
[Postman collection](../postman/Farm-to-Market.postman_collection.json) for executable requests.

## Appendix B — Deliverables

| Artefact | Location |
| --- | --- |
| Source code | `src/main/java/com/farmtomarket` |
| Migrations and seed data | `src/main/resources/db/migration` |
| Unit and integration tests | `src/test/java` |
| Database setup | Local PostgreSQL 15+ service; commands in `README.md` §4 |
| Postman collection | `postman/Farm-to-Market.postman_collection.json` |
| README (setup and demo accounts) | `README.md` |
| Architecture and ERD | `docs/architecture.md`, `docs/database-design.md` |
