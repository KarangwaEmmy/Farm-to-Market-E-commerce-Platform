# Architecture

## 0. Use cases

```mermaid
flowchart LR
    Admin((Administrator))
    Farmer((Farmer))
    Buyer((Buyer))

    subgraph Platform
        UC1[Register / login / refresh]
        UC2[Manage users and roles]
        UC3[Approve farmer verification]
        UC4[Manage farms and crops]
        UC5[Manage listings and submit for approval]
        UC6[Moderate listings]
        UC7[Adjust stock]
        UC8[Browse marketplace and quote prices]
        UC9[Maintain cart]
        UC10[Checkout multi-seller order]
        UC11[Confirm / prepare / ship / deliver]
        UC12[Reject supplier order]
        UC13[Cancel unconfirmed order]
    end

    Admin --> UC1
    Admin --> UC2
    Admin --> UC3
    Admin --> UC6
    Farmer --> UC1
    Farmer --> UC4
    Farmer --> UC5
    Farmer --> UC7
    Farmer --> UC11
    Farmer --> UC12
    Buyer --> UC1
    Buyer --> UC8
    Buyer --> UC9
    Buyer --> UC10
    Buyer --> UC13
```

## 1. System context

```mermaid
flowchart LR
    Farmer[Farmer] -->|REST / JSON| API[Farm-to-Market API]
    Buyer[Buyer] -->|REST / JSON| API
    Admin[Administrator] -->|REST / JSON| API
    API --> DB[(PostgreSQL 16)]
    API --> Docs[Swagger UI / OpenAPI]
    Client[Postman / SPA] -->|REST / JSON| API
```

Single deployable Spring Boot application backed by one PostgreSQL database. There is no message broker,
cache or external service; everything required by the exam scope runs in-process.

## 2. Layered architecture

```mermaid
flowchart TB
    subgraph Presentation
        C[Controllers<br/>DTO in / DTO out]
        S[GlobalExceptionHandler<br/>ApiResponseAdvice]
    end
    subgraph Application
        SV[Services<br/>transactions + business rules]
        PR[PricingService / InventoryService<br/>cross-module operations]
    end
    subgraph Domain
        E[Entities / enums]
        D[Repositories<br/>Spring Data JPA]
    end
    subgraph Infrastructure
        SEC[Spring Security + JWT filter]
        FW[Flyway migrations]
        AU[Audit + notifications]
    end
    C --> SV
    SV --> D
    SV --> PR
    PR --> D
    D --> E
    SEC --> C
    FW --> DB[(PostgreSQL)]
    D --> DB
    S -.-> C
```

Rules enforced throughout the codebase:

- Controllers never touch entities or repositories; they resolve the caller via `CurrentUser` and delegate.
- Services accept explicit actor IDs so authorization/ownership is enforced in one testable place.
- Cross-module collaboration happens through services (`InventoryService`, `PricingService`,
  `NotificationService`, `AuditService`), never by reaching into another module's repositories from a controller.
- All write use cases are `@Transactional`; inventory reservations run in `MANDATORY` propagation so they
  always join the checkout transaction.

## 3. Modules

| Module | Responsibility | Key classes |
| --- | --- | --- |
| `auth` | Registration, login, refresh rotation, logout | `AuthService`, `AuthController` |
| `security` | JWT parsing, principal, filter chain, method security | `JwtService`, `JwtAuthenticationFilter`, `SecurityConfig` |
| `user` | Users, roles, permissions, admin operations | `UserService` |
| `farmer` | Farmer profile and verification workflow | `FarmerService` |
| `farm` | Farms and farm crops | `FarmService` |
| `category` | Category tree with cycle prevention | `CategoryService` |
| `product` | Products and reference data | `ProductService`, `ReferenceService` |
| `listing` | Listings, moderation, pricing tiers | `ListingService`, `PricingService` |
| `inventory` | Stock, movements, reservations | `InventoryService` |
| `buyer` | Buyer profile | `BuyerService` |
| `cart` | Cart with live pricing | `CartService` |
| `order` | Checkout, orders, supplier orders, fulfilment | `OrderService` |
| `shipment` | Shipments written by the fulfilment workflow | `ShipmentService` |
| `notification` | Notification records written by workflows | `NotificationService` |
| `audit` | Audit rows written by workflows | `AuditService` |

## 4. Security flow

- Access token: HS256 JWT, 15 minutes, claims `sub` (email), `uid`, `roles`, `permissions`.
- `JwtAuthenticationFilter` validates the token and puts a `UserPrincipal` in the `SecurityContext`;
  missing or invalid tokens get `401` through the REST entry point.
- Refresh token: random opaque value, SHA-256 hashed at rest, rotated on use, revoked on logout.
- `@PreAuthorize` enforces coarse permissions; services enforce ownership (farmer owns listing/order,
  buyer owns cart/order, admin bypass).
- Authentication failures and access denials are rendered through the same `ApiResponse` envelope.

## 5. Checkout sequence (multi-seller)

```mermaid
sequenceDiagram
    participant Buyer
    participant OrderController
    participant OrderService
    participant CartRepo
    participant PricingService
    participant InventoryService
    participant DB
    Buyer->>OrderController: POST /orders/checkout {delivery, idempotencyKey}
    OrderController->>OrderService: checkout(buyerId, request)
    OrderService->>DB: existing order by idempotency key?
    alt replay
        OrderService-->>Buyer: existing order (200)
    end
    OrderService->>CartRepo: load cart + items
    loop each item
        OrderService->>PricingService: priceFor(listing, qty)
        OrderService->>OrderService: validate availability, snapshot line
    end
    OrderService->>OrderService: subtotal, delivery fee, VAT, total
    OrderService->>DB: insert order + supplier orders per farmer + items
    Note over OrderService,DB: items sorted by listing id
    loop each item
        OrderService->>InventoryService: reserve(...)
        InventoryService->>DB: SELECT ... FOR UPDATE (pessimistic)
        InventoryService->>DB: increment reserved, insert reservation + movement
    end
    OrderService->>DB: clear cart, history, audit, notifications
    OrderService-->>Buyer: 201 order detail
```

Any failure (pricing, availability, stock) rolls back order creation and all reservations, so the buyer's
cart and stock remain untouched.

## 6. Supplier order state machine

```
PENDING_CONFIRMATION ──confirm──> CONFIRMED ──prepare──> PREPARING ──ship──> SHIPPED ──deliver──> DELIVERED
        │                            │                        │
        └──────────reject────────────┴────────reject──────────┴──> REJECTED
```

The parent order status is recomputed after every transition from the set of supplier statuses
(`PLACED → PROCESSING → COMPLETED` with `PARTIALLY_FULFILLED`/`CANCELLED` for mixed outcomes).

## 7. Reservation lifecycle

A reservation is `ACTIVE` from checkout (stock locked) and becomes `RELEASED` on cancel/reject or
`CONFIRMED` on delivery. `quantityReserved` tracks `ACTIVE` reservations; on-hand stock is only
decremented on `CONFIRMED`. Movements (`RESERVATION`, `RELEASE`, `SALE`) provide a complete audit trail
per listing.

## 8. Deployment

A locally installed PostgreSQL service provides the database (setup commands in `README.md` §4);
`mvn spring-boot:run` starts the API. Flyway applies migrations
before Hibernate validates the schema. The API is stateless, so multiple instances could run behind a load
balancer (JWT + database only); no session affinity is required.

## 9. Cross-cutting concerns

| Concern | Implementation |
| --- | --- |
| Response envelope | `ApiResponse` + `ApiResponseAdvice` |
| Error handling | `GlobalExceptionHandler` mapping domain exceptions to status codes |
| Validation | Jakarta Bean Validation on request DTOs |
| Auditing | `audit_logs` written by `AuditService` for privileged actions |
| Notifications | `notifications` written by `NotificationService` inside business transactions |
| Pagination | `PageResponse` wrapper over Spring Data pages |
| Time | UTC everywhere (`hibernate.jdbc.time_zone: UTC`), `Instant` in entities |
| Money | `BigDecimal`, 2-decimal display rounding, RWF default |
