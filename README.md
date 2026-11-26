# Farm-to-Market E-commerce Platform

A modular-monolith REST backend that connects Rwandan farmers directly with buyers. Farmers publish
graded produce with tiered pricing and live stock; buyers browse a public marketplace, build a cart and
check out across multiple farmers in a single order. Each farmer receives an independent supplier order
and drives it through confirmation, preparation, shipping and delivery while stock reservations prevent
overselling.

Built for the Web Services & SOA final project (implemented November 2026).

---

## 1. Scope

| Area | Status |
| --- | --- |
| Authentication (JWT access + rotating refresh tokens, BCrypt) | Complete |
| Users, roles, DB-driven permissions, admin user management | Complete |
| Farmer registration, verification workflow, public profiles | Complete |
| Farms and farm crops | Complete |
| Product catalogue, categories (tree), units, grades, currencies | Complete |
| Listings with moderation workflow, featured flag, price history | Complete |
| Tiered quantity pricing | Complete |
| Inventory, movements, low-stock alerts, pessimistic-lock reservations | Complete |
| Buyer profiles, delivery addresses | Complete |
| Shopping cart | Complete |
| Multi-seller checkout, orders, supplier orders, status history | Complete |
| Order fulfillment (confirm → prepare → ship → deliver / reject) | Complete |
| Shipments and tracking events | Complete |
| In-app notifications | Complete |
| Reports (admin, farmer, buyer summary and sales) | Complete |
| Audit trail | Complete |
| Payments | **Out of scope by instruction** (amounts/commission are computed and reported only) |

## 2. Technology

- Java 17 (see [limitations](#12-known-limitations)), Spring Boot 3.3.5, Maven
- Spring Web, Spring Security 6 (stateless JWT), Spring Data JPA / Hibernate 6
- PostgreSQL 16, Flyway migrations, Hibernate schema `validate`
- springdoc OpenAPI 2 (`/swagger-ui.html`, `/v3/api-docs`)
- JUnit 5, Mockito, MockMvc, H2 (unit tests), Spring Security Test
- Docker Compose for the database

> The brief suggests Java 21; the build machine only has JDK 17. The code uses no 21-only language
> features, so raising `<java.version>` in `pom.xml` is the only change needed.

## 3. Architecture

Modular monolith, package-by-feature under `com.farmtomarket`:

```
com.farmtomarket
├── auth            register/login/refresh/logout/password/email verification
├── security        JWT filter, user principal, security config
├── user            users, roles, permissions, addresses, admin APIs
├── farmer          farmer profiles + verification
├── farm            farms + farm crops
├── category        product category tree
├── product         products + reference data
├── listing         listings, moderation, tiered pricing, price history
├── inventory       stock, movements, reservations, low-stock
├── buyer           buyer profile
├── cart            shopping cart
├── order           checkout, orders, supplier orders, fulfillment state machine
├── shipment        shipments + tracking events
├── notification    in-app notifications
├── report          admin/farmer/buyer reporting
├── audit           audit log inspection
├── common          ApiResponse, exceptions, enums, BaseEntity
├── config          properties, OpenAPI, Jackson
└── bootstrap       demo data seeder
```

Controllers only speak DTOs; services own transactions and business rules; repositories are Spring Data
JPA. Every response is wrapped in the standard envelope by `ApiResponseAdvice`:

```json
{ "success": true, "message": "OK", "data": {}, "errors": null,
  "timestamp": "2026-11-26T12:00:00Z" }
```

See [docs/architecture.md](docs/architecture.md) for component, package and deployment diagrams, and
[docs/database-design.md](docs/database-design.md) for the ERD.

## 4. Getting started

### Prerequisites

- JDK 17+, Maven 3.9+
- Docker (for PostgreSQL)

### Steps

```bash
# 1. Start PostgreSQL (host port 5441 avoids collisions with a local PostgreSQL service)
docker compose up -d

# 2. Run the API (Flyway migrates and the demo seeder runs automatically)
mvn spring-boot:run

# 3. Open the docs
# Swagger UI : http://localhost:8080/swagger-ui.html
# OpenAPI    : http://localhost:8080/v3/api-docs
# Health     : http://localhost:8080/actuator/health
```

The database container maps `5441 -> 5432` because this machine already runs a native PostgreSQL on
5432. Change the mapping in `docker-compose.yml` and `DB_URL` together if needed. If port 8080 is also
occupied, start with `SERVER_PORT=8085 mvn spring-boot:run` (the Postman collection defaults to 8085).

### Configuration

| Variable | Default | Purpose |
| --- | --- | --- |
| `DB_URL` | `jdbc:postgresql://localhost:5441/farmtomarket` | JDBC URL |
| `DB_USERNAME` / `DB_PASSWORD` | `farm` / `farm123` | DB credentials |
| `JWT_SECRET` | demo secret | HMAC key, ≥ 32 chars |
| `JWT_ACCESS_MINUTES` | `15` | Access token lifetime |
| `JWT_REFRESH_DAYS` | `7` | Refresh token lifetime |
| `DEMO_DATA` | `true` | Seed demo accounts and an order at first start |
| `EXPOSE_AUTH_TOKENS` | `false` | Return reset/verification tokens in responses (demo only) |
| `CORS_ORIGINS` | `*` | Allowed origins |
| `SERVER_PORT` | `8080` | HTTP port |

### Demo accounts

Created only when the user table is empty and `app.demo-data.enabled=true`.

| Role | Email | Password |
| --- | --- | --- |
| Administrator | `admin@farmtomarket.rw` | `Admin@12345` |
| Farmer – Kigali Fresh Produce | `alice@farmtomarket.rw` | `Farmer@12345` |
| Farmer – Musanze Highland Farms | `eric@farmtomarket.rw` | `Farmer@12345` |
| Buyer – Kigali Grocers Ltd | `buyer@farmtomarket.rw` | `Buyer@12345` |
| Buyer – household | `household@farmtomarket.rw` | `Buyer@12345` |

The seeder also creates two farms, nine products, six approved listings with tier prices and stock, and
one multi-farmer order (Eric's supplier order already confirmed) so the demo starts with meaningful data.

## 5. Business workflows

### 5.1 Farmer onboarding

`POST /api/v1/auth/register` with `role=FARMER` creates the user, farmer profile and `PENDING` verification.
An administrator approves via `PATCH /api/v1/farmers/{id}/verification`. Only approved farmers can create
farms, crops and listings. Approvals are audited and notified.

### 5.2 Listing lifecycle

`DRAFT → PENDING_APPROVAL → APPROVED ⇄ SUSPENDED`, or `REJECTED`. Rejection requires a reason. Editing an
approved listing sends it back to moderation. Public search shows only `APPROVED`, unexpired listings.
Price changes append a price-history row.

### 5.3 Tiered pricing

Each listing owns sorted, non-overlapping quantity tiers. Checkout and cart pricing resolve the unit price
from the tier containing the quantity, falling back to the base price. Quantity must respect
`minOrderQuantity` / `maxOrderQuantity`.

### 5.4 Inventory and reservations

Stock is tracked as `quantityOnHand` and `quantityReserved`; available = on hand − reserved. Checkout
locks the inventory rows with `SELECT ... FOR UPDATE` in listing-id order (deadlock avoidance) and creates
`ACTIVE` reservations. Cancellation/rejection → `RELEASED` (stock restored). Delivery → `CONFIRMED`
(on-hand and reserved both decrease, `soldQuantity` increases). Every change writes an inventory movement
(`HARVEST`, `ADJUSTMENT`, `RESERVATION`, `RELEASE`, `SALE`). Adjustments cannot drop stock below the
reserved amount, and reservations can never exceed available stock — overselling is impossible.

### 5.5 Multi-seller checkout

One cart checkout produces one buyer `order` plus one `supplier_order` per farmer, with item snapshots
(product, unit price, quantity, line total). Checkout is transactional, validates listing availability and
pricing, and supports an optional `idempotencyKey` (unique per order) so retries do not duplicate orders.
The parent order status is derived from supplier orders:

- all `CANCELLED`/`REJECTED` → `CANCELLED`
- all `DELIVERED` → `COMPLETED`
- all terminal (`DELIVERED`/`REJECTED`/`CANCELLED`) → `PARTIALLY_FULFILLED`
- any `CONFIRMED`/`PREPARING`/`SHIPPED` → `PROCESSING`
- otherwise `PLACED`

Buyers may cancel only while every supplier order is still `PENDING_CONFIRMATION`.

### 5.6 Supplier order state machine

```
PENDING_CONFIRMATION ──confirm──> CONFIRMED ──prepare──> PREPARING ──ship──> SHIPPED ──deliver──> DELIVERED
        │                            │                        │
        └──────────reject────────────┴──────(reject)──────────┴──> REJECTED
```

`ship` creates a shipment with a tracking number and initial tracking event; `deliver` also finalises
inventory and marks the shipment delivered. Illegal transitions return `409 Conflict`. Buyers and farmers
are notified at each step, and transitions are audited.

### 5.7 Money

RWF by default. `total = subtotal + VAT(18%) + deliveryFee`, delivery fee `1500` waived for subtotals of
`50,000` or more. Commission (8%) is computed for reporting only. All monetary values are `BigDecimal`
with 2-decimal rounding.

## 6. API overview

All endpoints are under `/api/v1`, secured by `Authorization: Bearer <accessToken>` unless public.
Full request/response schemas: Swagger UI. Importable collection: [postman/Farm-to-Market.postman_collection.json](postman/Farm-to-Market.postman_collection.json).

| Group | Endpoints |
| --- | --- |
| Auth | `POST /auth/register`, `/login`, `/refresh`, `/logout`, `/forgot-password`, `/reset-password`, `/verify-email`, `/resend-verification`, `/change-password`; `GET /auth/me` |
| Users | `GET/PUT /users/me`, `GET /users`, `GET/PUT /users/{id}`, `PATCH /users/{id}/status`, `GET /users/{id}/roles` |
| Addresses | `GET/POST /addresses`, `PUT/DELETE /addresses/{id}`, `PATCH /addresses/{id}/default` |
| Farmers | `GET/PUT /farmers/me`, `GET /farmers`, `GET /farmers/{id}`, `PATCH /farmers/{id}/verification` |
| Farms | `GET /farms/mine`, `POST /farms`, `GET/PUT/DELETE /farms/{id}`, `GET/POST /farms/{id}/crops`, `PUT/DELETE /farms/{id}/crops/{cropId}` |
| Categories | `GET /categories`, `/tree`, `/{id}`; `POST`, `PUT/{id}`, `DELETE/{id}` (admin) |
| Products | `GET /products`, `/{id}`; `POST`, `PUT/{id}`, `DELETE/{id}` |
| Reference | `GET /reference/units`, `/grades`, `/currencies`, `/crops` |
| Listings | `GET /listings` (public search), `GET /listings/{id}`, `/{id}/price-quote`, `/{id}/price-history`, `GET /listings/mine`; `POST`, `PUT/{id}`, `DELETE/{id}`, `POST /{id}/submit`, `PATCH /{id}/moderation`, `/suspend`, `/featured` |
| Inventory | `GET /inventory`, `/low-stock`, `/{listingId}`, `/movements`; `POST /inventory/adjustments`, `PATCH /{listingId}/threshold` |
| Cart | `GET /cart`, `POST /cart/items`, `PUT /cart/items/{itemId}`, `DELETE /cart/items/{itemId}`, `DELETE /cart` |
| Orders | `POST /orders/checkout`, `GET /orders`, `GET /orders/{id}`, `POST /orders/{id}/cancel` |
| Farmer orders | `GET /farmer/orders`, `GET /farmer/orders/{id}`, `POST /{id}/confirm`, `/prepare`, `/reject`, `/ship`, `/deliver` |
| Shipments | `GET /shipments/{id}` |
| Notifications | `GET /notifications`, `/unread-count`, `PATCH /{id}/read`, `POST /read-all` |
| Reports | `GET /reports/admin/summary`, `/admin/sales`, `/farmer/summary`, `/farmer/sales`, `/buyer/summary` |
| Audit | `GET /audit-logs` |

### Error envelope

```json
{ "success": false, "message": "Only 120 KG of 'Vine-Ripened Tomatoes' are available.",
  "errors": null, "timestamp": "2026-11-26T12:00:00Z" }
```

Validation failures populate `errors` with field messages. Status codes: `400` validation/business rule,
`401` unauthenticated, `403` forbidden/ownership, `404` not found, `409` conflict/illegal state,
`422` invalid transition where applicable, `500` unexpected.

## 7. Security model

- Stateless JWT access tokens (HS256, 15 min) with `sub`, `uid`, `roles`, `permissions` claims.
- Opaque refresh tokens: random 256-bit value stored as SHA-256 hash, rotated on every refresh, revocable
  on logout. Refresh reuse returns `401`.
- Passwords hashed with BCrypt; account status enforced (`ACTIVE` only) on every request.
- DB-driven RBAC: roles `ADMIN`, `FARMER`, `BUYER` mapped to 19 permissions (`role_permissions`).
  Method security uses `@PreAuthorize` with authorities; ownership checks happen in services (services
  take actor IDs, never trust request-body ownership).
- CORS configurable; security headers enabled; stack traces and exception messages suppressed in responses.
- Audit log records security-relevant actions (user status, verification, moderation, orders, inventory).

| Permission set | ADMIN | FARMER | BUYER |
| --- | --- | --- | --- |
| Users / verification / categories / products / moderation / reports / audit | yes | – | – |
| Listings, inventory, supplier orders, shipments, farm, farmer sales | – | yes | – |
| Cart, checkout, buyer orders, buyer reporting, buyer profile, addresses | – | – | yes |

## 8. Database

Flyway migrations:

- `V1__initial_schema.sql` — 30+ tables, constraints, indexes, enum checks
- `V2__reference_data.sql` — roles, permissions, role-permission mappings, units, grades, currencies,
  categories, crops and varieties
- `V3__order_timestamps.sql` — audit column alignment for `orders`

Hibernate runs with `ddl-auto: validate`, so the entities and schema must agree. See the ERD and design
notes in [docs/database-design.md](docs/database-design.md).

## 9. Testing

```bash
mvn test        # unit tests (no database required)
```

Covered so far:

- `PricingServiceTest` — tier boundaries, open-ended tiers, base-price fallback, min/max enforcement
- `InventoryServiceTest` — reservation, overselling prevention, release, sale confirmation, stock shortfall

Integration tests (MockMvc against PostgreSQL) cover registration/login, authorization and ownership, and
the multi-seller checkout → fulfillment happy path. Run them with the database up:

```bash
docker compose up -d && mvn test -Dit.db=true
```

Integration tests provision data themselves through the demo seeder on the `farmtomarket_test` database
(created once with `docker exec farmtomarket-db createdb -U farm farmtomarket_test`).

## 10. Project layout

```
src/main/java/com/farmtomarket/   application code (package by feature)
src/main/resources/
├── application.yml               configuration
└── db/migration/                 Flyway migrations + seed reference data
src/test/java/                    unit and integration tests
docs/                             architecture, ERD, technical report
postman/                          Postman collection
docker-compose.yml                PostgreSQL 16
```

## 11. Design decisions

- **Modular monolith** — one deployable, clear package boundaries; exam scope favours delivery speed
  over distributed complexity.
- **Services accept actor IDs** — no reliance on `SecurityContext` inside services, so business rules are
  unit-testable and ownership is explicit.
- **DB-driven RBAC** — permissions in the schema rather than hard-coded roles; admins can be extended
  without code changes.
- **Reservations instead of decrementing stock at checkout** — buyer carts would otherwise hold stock
  hostage; reservations are explicit, reversible and auditable.
- **Derived parent-order status** — avoids duplicated state: supplier orders are the source of truth.
- **DTO-only API** — no entity leakage, stable contracts, Jackson non-null inclusion keeps payloads small.
- **Opaque refresh tokens** — rotation and revocation are simpler and safer than long-lived JWTs.

## 12. Known limitations

- Payments intentionally not implemented (per instructions); orders carry monetary snapshots for reporting.
- Email verification, password reset and notifications are in-app/exposed via API rather than SMTP; the
  token is returned in the response only when `EXPOSE_AUTH_TOKENS=true` (demo convenience).
- Java 17 instead of 21 (environment constraint).
- Demo seeder seeds on an empty user table only; re-run with `docker compose down -v` for a clean slate.
- Not included: file uploads (image URLs only), search indexing, rate limiting, multi-currency conversion.

## 13. Documentation

- [Architecture](docs/architecture.md)
- [Database design](docs/database-design.md)
- [Technical report](docs/technical-report.md)
- [Postman collection](postman/Farm-to-Market.postman_collection.json)
