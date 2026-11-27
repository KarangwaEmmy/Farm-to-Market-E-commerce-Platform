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
        UC7[Adjust stock and view movements]
        UC8[Browse marketplace and quote prices]
        UC9[Maintain cart and addresses]
        UC10[Checkout multi-seller order]
        UC11[Confirm / prepare / ship / deliver]
        UC12[Reject supplier order]
        UC13[Cancel unconfirmed order]
        UC14[Track shipment]
        UC15[View reports]
        UC16[Inspect audit trail]
        UC17[Receive notifications]
    end

    Admin --> UC1
    Admin --> UC2
    Admin --> UC3
    Admin --> UC6
    Admin --> UC15
    Admin --> UC16
    Admin --> UC17
    Farmer --> UC1
    Farmer --> UC4
    Farmer --> UC5
    Farmer --> UC7
    Farmer --> UC11
    Farmer --> UC12
    Farmer --> UC14
    Farmer --> UC15
    Farmer --> UC17
    Buyer --> UC1
    Buyer --> UC8
    Buyer --> UC9
    Buyer --> UC10
    Buyer --> UC13
    Buyer --> UC14
    Buyer --> UC15
    Buyer --> UC17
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

## 3. Module map

```mermaid
flowchart LR
    AUTH[auth] --> USER[user]
    AUTH --> FARMER[farmer]
    AUTH --> BUYER[buyer]
    USER --> RBAC[(roles / permissions)]
    FARMER --> FARM[farm]
    FARM --> CROP[crops]
    PRODUCT[product] --> CATEGORY[category]
    LISTING[listing] --> PRODUCT
    LISTING --> FARM
    LISTING --> PRICING[pricing]
    INVENTORY[inventory] --> LISTING
    CART[cart] --> LISTING
    ORDER[order] --> CART
    ORDER --> INVENTORY
    ORDER --> SHIPMENT[shipment]
    ORDER --> NOTIFY[notification]
    ORDER --> AUDIT[audit]
    REPORT[report] --> ORDER
    REPORT --> INVENTORY
    FARMER --> REPORT
```

| Module | Responsibility | Key classes |
| --- | --- | --- |
| `auth` | Registration, login, refresh rotation, password and email flows | `AuthService`, `AuthController` |
| `security` | JWT parsing, principal, filter chain, method security | `JwtService`, `JwtAuthenticationFilter`, `SecurityConfig` |
| `user` | Users, roles, permissions, addresses, admin operations | `UserService`, `AddressService` |
| `farmer` | Farmer profile and verification workflow | `FarmerService` |
| `farm` | Farms and farm crops | `FarmService` |
| `category` | Category tree with cycle prevention | `CategoryService` |
| `product` | Products and reference data | `ProductService`, `ReferenceService` |
| `listing` | Listings, moderation, pricing tiers, price history | `ListingService`, `PricingService` |
| `inventory` | Stock, movements, reservations, low-stock | `InventoryService` |
| `buyer` | Buyer profile | `BuyerService` |
| `cart` | Cart with live pricing | `CartService` |
| `order` | Checkout, orders, supplier orders, fulfillment | `OrderService` |
| `shipment` | Shipments and tracking events | `ShipmentService` |
| `notification` | In-app notifications | `NotificationService` |
| `report` | Aggregated reporting | `ReportService` |
| `audit` | Audit trail inspection | `AuditService` |

## 4. Security flow

```mermaid
sequenceDiagram
    participant Client
    participant Filter as JwtAuthenticationFilter
    participant Ctx as SecurityContext
    participant Controller
    participant Service
    Client->>Filter: Authorization: Bearer <access>
    Filter->>Filter: validate signature + expiry
    Filter->>Ctx: UserPrincipal (id, email, roles, permissions)
    Filter->>Client: 401 if missing/invalid
    Ctx->>Controller: authenticated request
    Controller->>Service: actorId + request DTO
    Service->>Service: permission (method security) + ownership check
    Service-->>Controller: DTO
    Controller-->>Client: ApiResponse
```

- Access token: HS256 JWT, 15 minutes, claims `sub` (email), `uid`, `roles`, `permissions`.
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

```mermaid
stateDiagram-v2
    [*] --> PENDING_CONFIRMATION
    PENDING_CONFIRMATION --> CONFIRMED: farmer confirms
    PENDING_CONFIRMATION --> REJECTED: farmer rejects (release stock)
    CONFIRMED --> PREPARING: prepare
    PREPARING --> SHIPPED: ship (creates shipment)
    SHIPPED --> DELIVERED: deliver (confirm sale)
    CONFIRMED --> REJECTED: reject
    PREPARING --> REJECTED: reject
    DELIVERED --> [*]
    REJECTED --> [*]
    note right of DELIVERED : Reservations confirmed · sold quantity increased · shipment delivered
```

The parent order status is recomputed after every transition from the set of supplier statuses
(`PLACED → PROCESSING → COMPLETED` with `PARTIALLY_FULFILLED`/`CANCELLED` for mixed outcomes).

## 7. Reservation lifecycle

```mermaid
stateDiagram-v2
    [*] --> ACTIVE: checkout (stock locked)
    ACTIVE --> RELEASED: cancel / reject
    ACTIVE --> CONFIRMED: delivery
    RELEASED --> [*]
    CONFIRMED --> [*]
```

`quantityReserved` tracks `ACTIVE` reservations; on-hand stock is only decremented on `CONFIRMED`.
Movements (`RESERVATION`, `RELEASE`, `SALE`) provide a complete audit trail per listing.

## 8. Deployment

```mermaid
flowchart LR
    subgraph Host
        API[Spring Boot :8085]
        PG[(PostgreSQL container :5441)]
    end
    API -->|JDBC| PG
    API -->|Flyway on startup| PG
    Swagger[Swagger UI] --> API
```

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
