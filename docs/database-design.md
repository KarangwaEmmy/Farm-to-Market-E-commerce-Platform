# Database design

PostgreSQL 16, schema managed by Flyway (`src/main/resources/db/migration`). Hibernate runs in
`validate` mode, so the entity model and physical schema are kept in lockstep.

- `V1__initial_schema.sql` — tables, keys, checks, indexes
- `V2__reference_data.sql` — roles, permissions, units, grades, currencies, categories, crops
- `V3__order_timestamps.sql` — `orders.created_at` alignment

## 1. Conventions

| Concern | Convention |
| --- | --- |
| Primary keys | `BIGSERIAL id`; externally exposed entities also carry `public_id UUID UNIQUE DEFAULT gen_random_uuid()` |
| Auditing | `created_at TIMESTAMPTZ NOT NULL DEFAULT now()`, `updated_at` where mutable (mapped by `BaseEntity`) |
| Enumerations | Stored as `VARCHAR` with `CHECK` constraints; mapped with `@Enumerated(EnumType.STRING)` |
| Money | `NUMERIC(14,2)`; quantities `NUMERIC(14,3)`/`NUMERIC(12,3)` |
| Currency | `CHAR(3)` (ISO-4217 code), FK to `currencies.code` where monetary snapshots are stored |
| Dates | `DATE` for harvest/expiry/planting; `TIMESTAMPTZ` for events |
| Deletes | Restricted on financial/order references; cascades only for owned children (cart items, tracking events) |

## 2. ERD — identity and access

```mermaid
erDiagram
    USERS ||--o{ USER_ROLES : has
    ROLES ||--o{ USER_ROLES : grants
    ROLES ||--o{ ROLE_PERMISSIONS : includes
    PERMISSIONS ||--o{ ROLE_PERMISSIONS : included_in
    USERS ||--o{ USER_ADDRESSES : owns
    USERS ||--o{ REFRESH_TOKENS : issues
    USERS ||--o{ PASSWORD_RESET_TOKENS : requests
    USERS ||--o{ EMAIL_VERIFICATION_TOKENS : verifies
    USERS ||--o{ LOGIN_HISTORY : logs
    USERS ||--o{ AUDIT_LOGS : performs

    USERS {
        bigint id PK
        uuid public_id
        varchar email UK
        varchar password_hash
        varchar first_name
        varchar last_name
        varchar phone
        varchar status
        boolean email_verified
        timestamptz created_at
    }
    ROLES {
        bigint id PK
        varchar code UK
        varchar name
    }
    PERMISSIONS {
        bigint id PK
        varchar code UK
        varchar description
    }
    USER_ROLES {
        bigint user_id FK
        bigint role_id FK
    }
    ROLE_PERMISSIONS {
        bigint role_id FK
        bigint permission_id FK
    }
    USER_ADDRESSES {
        bigint id PK
        uuid public_id
        bigint user_id FK
        varchar label
        varchar recipient_name
        varchar phone
        varchar line1
        varchar district
        boolean default_address
    }
    REFRESH_TOKENS {
        bigint id PK
        bigint user_id FK
        varchar token_hash UK
        timestamptz expires_at
        timestamptz revoked_at
    }
```

Passwords are BCrypt hashes; refresh/reset/verification tokens are stored only as SHA-256 hashes with
expiry and revocation timestamps.

## 3. ERD — farmers, farms and catalogue

```mermaid
erDiagram
    USERS ||--o| FARMER_PROFILES : "farmer account"
    USERS ||--o| BUYER_PROFILES : "buyer account"
    FARMER_PROFILES ||--o{ FARMS : owns
    FARMS ||--o{ FARM_CROPS : plans
    CROPS ||--o{ FARM_CROPS : planted
    CROPS ||--o{ CROP_VARIETIES : has
    CROP_VARIETIES ||--o{ FARM_CROPS : selected
    PRODUCT_CATEGORIES ||--o{ PRODUCT_CATEGORIES : parent_of
    PRODUCT_CATEGORIES ||--o{ PRODUCTS : classifies
    MEASUREMENT_UNITS ||--o{ PRODUCTS : default_unit
    PRODUCT_GRADES ||--o{ PRODUCTS : grade
    CURRENCIES ||--o{ PRODUCT_LISTINGS : priced_in

    FARMER_PROFILES {
        bigint id PK
        uuid public_id
        bigint user_id FK
        varchar business_name
        varchar national_id
        varchar verification_status
        bigint approved_by FK
        timestamptz approved_at
    }
    FARMS {
        bigint id PK
        uuid public_id
        bigint farmer_id FK
        varchar name
        varchar district
        varchar sector
        numeric latitude
        numeric longitude
        numeric size_hectares
        varchar ownership_type
    }
    FARM_CROPS {
        bigint id PK
        uuid public_id
        bigint farm_id FK
        bigint crop_id FK
        bigint variety_id FK
        numeric planted_area_hectares
        date planting_date
        date expected_harvest_date
        varchar status
    }
    PRODUCTS {
        bigint id PK
        uuid public_id
        bigint category_id FK
        varchar name UK
        bigint default_unit_id FK
        bigint grade_id FK
        boolean organic
        boolean active
    }
    PRODUCT_CATEGORIES {
        bigint id PK
        uuid public_id
        bigint parent_id FK
        varchar name
    }
```

## 4. ERD — listings, stock and pricing

```mermaid
erDiagram
    PRODUCTS ||--o{ PRODUCT_LISTINGS : listed_as
    FARMS ||--o{ PRODUCT_LISTINGS : produces
    FARMER_PROFILES ||--o{ PRODUCT_LISTINGS : sells
    MEASUREMENT_UNITS ||--o{ PRODUCT_LISTINGS : sold_in
    PRODUCT_LISTINGS ||--o{ LISTING_PRICE_TIERS : tiers
    PRODUCT_LISTINGS ||--o| INVENTORY : stock
    PRODUCT_LISTINGS ||--o{ INVENTORY_MOVEMENTS : movements
    PRODUCT_LISTINGS ||--o{ PRICE_HISTORY : price_changes
    INVENTORY ||--o{ INVENTORY_RESERVATIONS : reservations

    PRODUCT_LISTINGS {
        bigint id PK
        uuid public_id
        bigint product_id FK
        bigint farmer_id FK
        bigint farm_id FK
        bigint unit_id FK
        varchar title
        numeric base_price
        char currency FK
        numeric min_order_quantity
        numeric max_order_quantity
        date harvest_date
        date expiry_date
        varchar status
        boolean featured
        numeric sold_quantity
        timestamptz published_at
    }
    LISTING_PRICE_TIERS {
        bigint id PK
        bigint listing_id FK
        numeric min_quantity
        numeric max_quantity
        numeric unit_price
    }
    INVENTORY {
        bigint id PK
        uuid public_id
        bigint listing_id FK, UK
        numeric quantity_on_hand
        numeric quantity_reserved
        numeric low_stock_threshold
        bigint version
    }
    INVENTORY_MOVEMENTS {
        bigint id PK
        uuid public_id
        bigint listing_id FK
        varchar movement_type
        numeric quantity_delta
        varchar reference_type
        bigint reference_id
        varchar note
        bigint created_by FK
    }
```

**Pricing invariants** — tiers are sorted by `min_quantity`, non-overlapping, and only the last tier may be
open-ended. The application validates this on create/update; resolution iterates tiers and falls back to
`base_price`.

**Stock invariant** — `available = quantity_on_hand − quantity_reserved ≥ 0` at all times. Reservations are
created under `SELECT … FOR UPDATE` on the inventory row (pessimistic write lock) in ascending listing-id
order, which serialises concurrent checkouts and prevents overselling without lost updates.

## 5. ERD — commerce and fulfillment

```mermaid
erDiagram
    BUYER_PROFILES ||--o| SHOPPING_CARTS : owns
    SHOPPING_CARTS ||--o{ CART_ITEMS : contains
    PRODUCT_LISTINGS ||--o{ CART_ITEMS : added
    BUYER_PROFILES ||--o{ ORDERS : places
    ORDERS ||--o{ SUPPLIER_ORDERS : splits_into
    FARMER_PROFILES ||--o{ SUPPLIER_ORDERS : fulfils
    ORDERS ||--o{ ORDER_ITEMS : contains
    SUPPLIER_ORDERS ||--o{ ORDER_ITEMS : groups
    PRODUCT_LISTINGS ||--o{ ORDER_ITEMS : snapshots
    SUPPLIER_ORDERS ||--o| SHIPMENTS : ships_via
    SHIPMENTS ||--o{ SHIPMENT_TRACKING_EVENTS : tracks
    SUPPLIER_ORDERS ||--o{ ORDER_STATUS_HISTORY : transitions
    ORDER_ITEMS ||--o{ INVENTORY_RESERVATIONS : reserves

    ORDERS {
        bigint id PK
        uuid public_id
        varchar order_number UK
        bigint buyer_id FK
        varchar status
        numeric subtotal
        numeric delivery_fee
        numeric tax_amount
        numeric total_amount
        char currency
        varchar delivery_recipient
        varchar delivery_phone
        varchar delivery_address
        varchar delivery_district
        uuid idempotency_key UK
        timestamptz placed_at
    }
    SUPPLIER_ORDERS {
        bigint id PK
        uuid public_id
        varchar supplier_order_number UK
        bigint order_id FK
        bigint farmer_id FK
        varchar status
        numeric subtotal
        varchar rejection_reason
    }
    ORDER_ITEMS {
        bigint id PK
        uuid public_id
        bigint order_id FK
        bigint supplier_order_id FK
        bigint listing_id FK
        varchar product_name
        varchar farm_name
        varchar unit_code
        numeric quantity
        numeric unit_price
        numeric line_total
    }
    INVENTORY_RESERVATIONS {
        bigint id PK
        uuid public_id
        bigint inventory_id FK
        bigint order_item_id FK
        numeric quantity
        varchar status
        timestamptz released_at
    }
    SHIPMENTS {
        bigint id PK
        uuid public_id
        varchar tracking_number UK
        bigint supplier_order_id FK, UK
        varchar logistics_provider
        varchar status
        timestamptz estimated_delivery
        timestamptz delivered_at
    }
```

| Table | Integrity / indexes |
| --- | --- |
| `orders` | `order_number` unique, `idempotency_key` unique, `idx_orders_buyer(buyer_id, placed_at DESC)` |
| `supplier_orders` | `supplier_order_number` unique; `idx_supplier_orders_order`, `idx_supplier_orders_farmer(farmer_id, status)` |
| `order_items` | snapshots product name, farm name, unit code and price at checkout — historical records survive catalogue edits |
| `inventory_reservations` | partial index on `status='ACTIVE'`; one ACTIVE reservation per order item enforced by application logic |
| `shipments` | one shipment per supplier order (`UNIQUE supplier_order_id`) |

Order totals are immutable snapshots: `total = subtotal + delivery_fee + tax_amount`. Supplier order
subtotal is the sum of its items. Parent order status is derived in `OrderService` from supplier statuses,
not stored redundantly.

## 6. ERD — platform services

```mermaid
erDiagram
    USERS ||--o{ NOTIFICATIONS : receives
    USERS ||--o{ AUDIT_LOGS : actor

    NOTIFICATIONS {
        bigint id PK
        uuid public_id
        bigint user_id FK
        varchar title
        varchar message
        varchar type
        boolean read_flag
        timestamptz read_at
    }
    AUDIT_LOGS {
        bigint id PK
        uuid public_id
        bigint actor_id FK
        varchar action
        varchar entity_type
        varchar entity_id
        varchar details
        timestamptz created_at
    }
    LOGIN_HISTORY {
        bigint id PK
        bigint user_id FK
        varchar email_attempted
        boolean successful
        varchar ip_address
        varchar user_agent
        timestamptz created_at
    }
```

## 7. Enum reference

| Domain | Values |
| --- | --- |
| `UserStatus` | `ACTIVE`, `INACTIVE`, `SUSPENDED`, `PENDING_VERIFICATION` |
| `FarmerVerificationStatus` | `PENDING`, `APPROVED`, `REJECTED`, `SUSPENDED` |
| `ListingStatus` | `DRAFT`, `PENDING_APPROVAL`, `APPROVED`, `REJECTED`, `SUSPENDED` |
| `OrderStatus` | `PLACED`, `PROCESSING`, `PARTIALLY_FULFILLED`, `COMPLETED`, `CANCELLED` |
| `SupplierOrderStatus` | `PENDING_CONFIRMATION`, `CONFIRMED`, `PREPARING`, `SHIPPED`, `DELIVERED`, `REJECTED`, `CANCELLED` |
| `ReservationStatus` | `ACTIVE`, `RELEASED`, `CONFIRMED` |
| `MovementType` | `HARVEST`, `ADJUSTMENT`, `RESERVATION`, `RELEASE`, `SALE` |
| `ShipmentStatus` | `CREATED`, `IN_TRANSIT`, `DELIVERED`, `FAILED`, `CANCELLED` |
| `OwnershipType` | `OWNED`, `LEASED`, `SHARED`, `COOPERATIVE` |
| `BuyerType` | `HOUSEHOLD`, `RESTAURANT`, `RETAILER`, `PROCESSOR`, `INSTITUTION` |

## 8. Reference data

- 3 roles, 19 permissions with role mappings:
  - ADMIN: `USER_MANAGE`, `FARMER_APPROVE`, `CATEGORY_MANAGE`, `PRODUCT_MANAGE`, `LISTING_MODERATE`,
    `REPORT_ADMIN`, `AUDIT_VIEW`
  - FARMER: `LISTING_MANAGE`, `INVENTORY_MANAGE`, `FARMER_ORDER_MANAGE`, `SHIPMENT_MANAGE`,
    `REPORT_FARMER`, `FARM_MANAGE`, `FARMER_PROFILE_MANAGE`
  - BUYER: `CART_MANAGE`, `ORDER_PLACE`, `REPORT_BUYER`, `BUYER_PROFILE_MANAGE`, `ADDRESS_MANAGE`
- 9 measurement units, 4 grades, 5 currencies, 8 root + 22 child categories, 19 crops, 14 varieties.
- Sequence values are advanced after explicit-ID inserts so application inserts never collide.

## 9. Migration and seeding notes

1. Flyway applies `V1`–`V3` on startup; Hibernate then validates every mapped column.
2. `V2` seeds reference data only — no demo users.
3. Demo users, farms, products, listings and one sample order are created by the application seeder when
   `app.demo-data.enabled=true` **and** the user table is empty. This keeps migrations deterministic and
   lets graders reset by dropping and recreating the database (README §12).
4. Timezone is UTC for all timestamp storage; API responses use ISO-8601 instants.
