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

## 2. Entity-relationship model

```mermaid
erDiagram
    USERS ||--o| FARMER_PROFILES : farmer
    USERS ||--o| BUYER_PROFILES : buyer
    FARMER_PROFILES ||--o{ FARMS : owns
    FARMS ||--o{ FARM_CROPS : plans
    PRODUCT_CATEGORIES ||--o{ PRODUCTS : classifies
    PRODUCTS ||--o{ PRODUCT_LISTINGS : listed_as
    FARMS ||--o{ PRODUCT_LISTINGS : produces
    FARMER_PROFILES ||--o{ PRODUCT_LISTINGS : sells
    PRODUCT_LISTINGS ||--o{ LISTING_PRICE_TIERS : tiers
    PRODUCT_LISTINGS ||--o| INVENTORY : stock
    INVENTORY ||--o{ INVENTORY_RESERVATIONS : reserves
    BUYER_PROFILES ||--o| SHOPPING_CARTS : owns
    SHOPPING_CARTS ||--o{ CART_ITEMS : contains
    PRODUCT_LISTINGS ||--o{ CART_ITEMS : added
    BUYER_PROFILES ||--o{ ORDERS : places
    ORDERS ||--o{ SUPPLIER_ORDERS : splits_into
    FARMER_PROFILES ||--o{ SUPPLIER_ORDERS : fulfils
    ORDERS ||--o{ ORDER_ITEMS : contains
    SUPPLIER_ORDERS ||--o{ ORDER_ITEMS : groups
    ORDER_ITEMS ||--o{ INVENTORY_RESERVATIONS : reserves
    SUPPLIER_ORDERS ||--o| SHIPMENTS : ships_via
```

The diagram shows the core domain and its cardinalities. Service-side tables (refresh tokens, audit log,
notifications, login history, price history, movements, order status history, tracking events) complete
the 37-table schema but are omitted here for readability. Passwords are BCrypt hashes; refresh tokens are
stored only as SHA-256 hashes with expiry and revocation timestamps.

**Pricing invariants** — tiers are sorted by `min_quantity`, non-overlapping, and only the last tier may be
open-ended. The application validates this on create/update; resolution iterates tiers and falls back to
`base_price`.

**Stock invariant** — `available = quantity_on_hand − quantity_reserved ≥ 0` at all times. Reservations are
created under `SELECT … FOR UPDATE` on the inventory row (pessimistic write lock) in ascending listing-id
order, which serialises concurrent checkouts and prevents overselling without lost updates.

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

## 3. Enum reference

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

## 4. Reference data

- 3 roles, 19 permissions with role mappings:
  - ADMIN: `USER_MANAGE`, `FARMER_APPROVE`, `CATEGORY_MANAGE`, `PRODUCT_MANAGE`, `LISTING_MODERATE`,
    `REPORT_ADMIN`, `AUDIT_VIEW`
  - FARMER: `LISTING_MANAGE`, `INVENTORY_MANAGE`, `FARMER_ORDER_MANAGE`, `SHIPMENT_MANAGE`,
    `REPORT_FARMER`, `FARM_MANAGE`, `FARMER_PROFILE_MANAGE`
  - BUYER: `CART_MANAGE`, `ORDER_PLACE`, `REPORT_BUYER`, `BUYER_PROFILE_MANAGE`, `ADDRESS_MANAGE`
- 9 measurement units, 4 grades, 5 currencies, 8 root + 22 child categories, 19 crops, 14 varieties.
- Sequence values are advanced after explicit-ID inserts so application inserts never collide.

## 5. Migration and seeding notes

1. Flyway applies `V1`–`V3` on startup; Hibernate then validates every mapped column.
2. `V2` seeds reference data only — no demo users.
3. Demo users, farms, products, listings and one sample order are created by the application seeder when
   `app.demo-data.enabled=true` **and** the user table is empty. This keeps migrations deterministic and
   lets graders reset by dropping and recreating the database (README §12).
4. Timezone is UTC for all timestamp storage; API responses use ISO-8601 instants.
