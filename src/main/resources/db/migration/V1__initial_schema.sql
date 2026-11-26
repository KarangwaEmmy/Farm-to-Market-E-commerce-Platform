-- =====================================================================
-- Farm-to-Market :: Initial schema
-- PostgreSQL 16 / Flyway V1
-- =====================================================================

-- ---------------------------------------------------------------------
-- A. Authentication and users
-- ---------------------------------------------------------------------
CREATE TABLE roles (
    id          BIGSERIAL PRIMARY KEY,
    code        VARCHAR(40)  NOT NULL UNIQUE,
    name        VARCHAR(80)  NOT NULL,
    description VARCHAR(255)
);

CREATE TABLE permissions (
    id          BIGSERIAL PRIMARY KEY,
    code        VARCHAR(60)  NOT NULL UNIQUE,
    description VARCHAR(255)
);

CREATE TABLE role_permissions (
    role_id       BIGINT NOT NULL REFERENCES roles (id) ON DELETE CASCADE,
    permission_id BIGINT NOT NULL REFERENCES permissions (id) ON DELETE CASCADE,
    PRIMARY KEY (role_id, permission_id)
);

CREATE TABLE users (
    id             BIGSERIAL PRIMARY KEY,
    public_id      UUID         NOT NULL UNIQUE DEFAULT gen_random_uuid(),
    email          VARCHAR(150) NOT NULL UNIQUE,
    password_hash  VARCHAR(100) NOT NULL,
    first_name     VARCHAR(80)  NOT NULL,
    last_name      VARCHAR(80)  NOT NULL,
    phone          VARCHAR(30),
    status         VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE'
                   CHECK (status IN ('ACTIVE', 'SUSPENDED')),
    email_verified BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX idx_users_status ON users (status);
CREATE INDEX idx_users_created_at ON users (created_at);

CREATE TABLE user_roles (
    user_id BIGINT NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    role_id BIGINT NOT NULL REFERENCES roles (id) ON DELETE CASCADE,
    PRIMARY KEY (user_id, role_id)
);

CREATE TABLE user_addresses (
    id             BIGSERIAL PRIMARY KEY,
    public_id      UUID        NOT NULL UNIQUE DEFAULT gen_random_uuid(),
    user_id        BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    label          VARCHAR(60) NOT NULL,
    recipient_name VARCHAR(120) NOT NULL,
    phone          VARCHAR(30) NOT NULL,
    line1          VARCHAR(200) NOT NULL,
    line2          VARCHAR(200),
    district       VARCHAR(80) NOT NULL,
    sector         VARCHAR(80),
    is_default     BOOLEAN     NOT NULL DEFAULT FALSE,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_addresses_user ON user_addresses (user_id);

CREATE TABLE refresh_tokens (
    id         BIGSERIAL PRIMARY KEY,
    user_id    BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    token_hash VARCHAR(64) NOT NULL UNIQUE,
    expires_at TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_refresh_tokens_user ON refresh_tokens (user_id);

CREATE TABLE password_reset_tokens (
    id         BIGSERIAL PRIMARY KEY,
    user_id    BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    token_hash VARCHAR(64) NOT NULL UNIQUE,
    expires_at TIMESTAMPTZ NOT NULL,
    used_at    TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE email_verification_tokens (
    id         BIGSERIAL PRIMARY KEY,
    user_id    BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    token_hash VARCHAR(64) NOT NULL UNIQUE,
    expires_at TIMESTAMPTZ NOT NULL,
    used_at    TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE login_history (
    id             BIGSERIAL PRIMARY KEY,
    user_id        BIGINT REFERENCES users (id) ON DELETE SET NULL,
    email_attempted VARCHAR(150) NOT NULL,
    success        BOOLEAN      NOT NULL,
    ip_address     VARCHAR(64),
    user_agent     VARCHAR(255),
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX idx_login_history_user ON login_history (user_id, created_at DESC);

CREATE TABLE audit_logs (
    id          BIGSERIAL PRIMARY KEY,
    actor_id    BIGINT REFERENCES users (id) ON DELETE SET NULL,
    action      VARCHAR(80)  NOT NULL,
    entity_type VARCHAR(60)  NOT NULL,
    entity_id   VARCHAR(60),
    details     VARCHAR(2000),
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX idx_audit_entity ON audit_logs (entity_type, entity_id);
CREATE INDEX idx_audit_actor ON audit_logs (actor_id);

-- ---------------------------------------------------------------------
-- B. Farmer and farm management
-- ---------------------------------------------------------------------
CREATE TABLE farmer_profiles (
    id                  BIGSERIAL PRIMARY KEY,
    public_id           UUID         NOT NULL UNIQUE DEFAULT gen_random_uuid(),
    user_id             BIGINT       NOT NULL UNIQUE REFERENCES users (id) ON DELETE CASCADE,
    business_name       VARCHAR(150) NOT NULL,
    national_id         VARCHAR(40),
    bio                 VARCHAR(2000),
    district            VARCHAR(80),
    verification_status VARCHAR(20)  NOT NULL DEFAULT 'PENDING'
                        CHECK (verification_status IN ('PENDING', 'APPROVED', 'REJECTED')),
    rejection_reason    VARCHAR(255),
    approved_by         BIGINT REFERENCES users (id) ON DELETE SET NULL,
    approved_at         TIMESTAMPTZ,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX idx_farmer_verification ON farmer_profiles (verification_status);

CREATE TABLE farms (
    id              BIGSERIAL PRIMARY KEY,
    public_id       UUID         NOT NULL UNIQUE DEFAULT gen_random_uuid(),
    farmer_id       BIGINT       NOT NULL REFERENCES farmer_profiles (id) ON DELETE CASCADE,
    name            VARCHAR(150) NOT NULL,
    description     VARCHAR(2000),
    address_line    VARCHAR(200),
    district        VARCHAR(80)  NOT NULL,
    sector          VARCHAR(80),
    latitude        NUMERIC(9, 6) CHECK (latitude BETWEEN -90 AND 90),
    longitude       NUMERIC(9, 6) CHECK (longitude BETWEEN -180 AND 180),
    size_hectares   NUMERIC(12, 2) NOT NULL CHECK (size_hectares > 0),
    ownership_type  VARCHAR(20)  NOT NULL DEFAULT 'OWNED'
                    CHECK (ownership_type IN ('OWNED', 'LEASED', 'SHARED')),
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    UNIQUE (farmer_id, name)
);
CREATE INDEX idx_farms_farmer ON farms (farmer_id);
CREATE INDEX idx_farms_district ON farms (district);

CREATE TABLE crops (
    id          BIGSERIAL PRIMARY KEY,
    public_id   UUID         NOT NULL UNIQUE DEFAULT gen_random_uuid(),
    name        VARCHAR(100) NOT NULL UNIQUE,
    description VARCHAR(2000),
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE crop_varieties (
    id          BIGSERIAL PRIMARY KEY,
    public_id   UUID         NOT NULL UNIQUE DEFAULT gen_random_uuid(),
    crop_id     BIGINT       NOT NULL REFERENCES crops (id) ON DELETE CASCADE,
    name        VARCHAR(100) NOT NULL,
    description VARCHAR(255),
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    UNIQUE (crop_id, name)
);

CREATE TABLE farm_crops (
    id                     BIGSERIAL PRIMARY KEY,
    public_id              UUID         NOT NULL UNIQUE DEFAULT gen_random_uuid(),
    farm_id                BIGINT       NOT NULL REFERENCES farms (id) ON DELETE CASCADE,
    crop_id                BIGINT       NOT NULL REFERENCES crops (id) ON DELETE RESTRICT,
    variety_id             BIGINT REFERENCES crop_varieties (id) ON DELETE SET NULL,
    planted_area_hectares  NUMERIC(12, 2) CHECK (planted_area_hectares > 0),
    planting_date          DATE,
    expected_harvest_date  DATE,
    status                 VARCHAR(20)  NOT NULL DEFAULT 'GROWING'
                           CHECK (status IN ('PLANNED', 'GROWING', 'HARVESTED')),
    notes                  VARCHAR(255),
    created_at             TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at             TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX idx_farm_crops_farm ON farm_crops (farm_id);

-- ---------------------------------------------------------------------
-- C. Products and marketplace
-- ---------------------------------------------------------------------
CREATE TABLE product_categories (
    id          BIGSERIAL PRIMARY KEY,
    public_id   UUID         NOT NULL UNIQUE DEFAULT gen_random_uuid(),
    parent_id   BIGINT REFERENCES product_categories (id) ON DELETE SET NULL,
    name        VARCHAR(100) NOT NULL,
    description VARCHAR(255),
    active      BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uq_categories_name_parent
    ON product_categories (COALESCE(parent_id, 0), lower(name));
CREATE INDEX idx_categories_parent ON product_categories (parent_id);

CREATE TABLE measurement_units (
    id     BIGSERIAL PRIMARY KEY,
    code   VARCHAR(20) NOT NULL UNIQUE,
    label  VARCHAR(60) NOT NULL,
    active BOOLEAN     NOT NULL DEFAULT TRUE
);

CREATE TABLE product_grades (
    id         BIGSERIAL PRIMARY KEY,
    code       VARCHAR(20) NOT NULL UNIQUE,
    label      VARCHAR(60) NOT NULL,
    sort_order INT         NOT NULL DEFAULT 0
);

CREATE TABLE currencies (
    code   CHAR(3) PRIMARY KEY,
    name   VARCHAR(60) NOT NULL,
    symbol VARCHAR(10)
);

CREATE TABLE products (
    id              BIGSERIAL PRIMARY KEY,
    public_id       UUID         NOT NULL UNIQUE DEFAULT gen_random_uuid(),
    category_id     BIGINT       NOT NULL REFERENCES product_categories (id) ON DELETE RESTRICT,
    name            VARCHAR(150) NOT NULL UNIQUE,
    description     VARCHAR(2000),
    default_unit_id BIGINT       NOT NULL REFERENCES measurement_units (id) ON DELETE RESTRICT,
    grade_id        BIGINT       NOT NULL REFERENCES product_grades (id) ON DELETE RESTRICT,
    organic         BOOLEAN      NOT NULL DEFAULT FALSE,
    active          BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX idx_products_category ON products (category_id);

CREATE TABLE product_listings (
    id                 BIGSERIAL PRIMARY KEY,
    public_id          UUID           NOT NULL UNIQUE DEFAULT gen_random_uuid(),
    product_id         BIGINT         NOT NULL REFERENCES products (id) ON DELETE RESTRICT,
    farmer_id          BIGINT         NOT NULL REFERENCES farmer_profiles (id) ON DELETE CASCADE,
    farm_id            BIGINT         NOT NULL REFERENCES farms (id) ON DELETE RESTRICT,
    title              VARCHAR(200)   NOT NULL,
    description        VARCHAR(2000),
    image_url          VARCHAR(500),
    unit_id            BIGINT         NOT NULL REFERENCES measurement_units (id) ON DELETE RESTRICT,
    min_order_quantity NUMERIC(12, 3) NOT NULL DEFAULT 1 CHECK (min_order_quantity > 0),
    max_order_quantity NUMERIC(12, 3)
                       CHECK (max_order_quantity IS NULL OR max_order_quantity >= min_order_quantity),
    base_price         NUMERIC(14, 2) NOT NULL CHECK (base_price > 0),
    currency           CHAR(3)        NOT NULL DEFAULT 'RWF' REFERENCES currencies (code),
    harvest_date       DATE,
    expiry_date        DATE,
    status             VARCHAR(20)    NOT NULL DEFAULT 'DRAFT'
                       CHECK (status IN ('DRAFT', 'PENDING_APPROVAL', 'APPROVED', 'REJECTED', 'SUSPENDED')),
    moderation_note    VARCHAR(255),
    featured           BOOLEAN        NOT NULL DEFAULT FALSE,
    sold_quantity      NUMERIC(14, 3) NOT NULL DEFAULT 0 CHECK (sold_quantity >= 0),
    published_at       TIMESTAMPTZ,
    created_at         TIMESTAMPTZ    NOT NULL DEFAULT now(),
    updated_at         TIMESTAMPTZ    NOT NULL DEFAULT now(),
    CHECK (expiry_date IS NULL OR harvest_date IS NULL OR expiry_date > harvest_date)
);
CREATE INDEX idx_listings_status ON product_listings (status);
CREATE INDEX idx_listings_farmer ON product_listings (farmer_id);
CREATE INDEX idx_listings_product ON product_listings (product_id);
CREATE INDEX idx_listings_farm ON product_listings (farm_id);
CREATE INDEX idx_listings_featured ON product_listings (featured);
CREATE INDEX idx_listings_base_price ON product_listings (base_price);
CREATE INDEX idx_listings_published_at ON product_listings (published_at DESC);

CREATE TABLE listing_price_tiers (
    id           BIGSERIAL PRIMARY KEY,
    listing_id   BIGINT         NOT NULL REFERENCES product_listings (id) ON DELETE CASCADE,
    min_quantity NUMERIC(12, 3) NOT NULL CHECK (min_quantity >= 0),
    max_quantity NUMERIC(12, 3)
                 CHECK (max_quantity IS NULL OR max_quantity >= min_quantity),
    unit_price   NUMERIC(14, 2) NOT NULL CHECK (unit_price > 0),
    UNIQUE (listing_id, min_quantity)
);

CREATE TABLE price_history (
    id             BIGSERIAL PRIMARY KEY,
    listing_id     BIGINT         NOT NULL REFERENCES product_listings (id) ON DELETE CASCADE,
    unit_price     NUMERIC(14, 2) NOT NULL CHECK (unit_price > 0),
    effective_from TIMESTAMPTZ    NOT NULL DEFAULT now(),
    created_by     BIGINT REFERENCES users (id) ON DELETE SET NULL,
    created_at     TIMESTAMPTZ    NOT NULL DEFAULT now()
);
CREATE INDEX idx_price_history_listing ON price_history (listing_id, effective_from DESC);

-- ---------------------------------------------------------------------
-- D. Buyer management
-- ---------------------------------------------------------------------
CREATE TABLE buyer_profiles (
    id            BIGSERIAL PRIMARY KEY,
    public_id     UUID         NOT NULL UNIQUE DEFAULT gen_random_uuid(),
    user_id       BIGINT       NOT NULL UNIQUE REFERENCES users (id) ON DELETE CASCADE,
    business_name VARCHAR(150),
    buyer_type    VARCHAR(30)  NOT NULL DEFAULT 'HOUSEHOLD'
                  CHECK (buyer_type IN ('HOUSEHOLD', 'RESTAURANT', 'RETAILER', 'PROCESSOR', 'INSTITUTION')),
    tin_number    VARCHAR(40),
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- ---------------------------------------------------------------------
-- E. Inventory
-- ---------------------------------------------------------------------
CREATE TABLE inventory (
    id                   BIGSERIAL PRIMARY KEY,
    public_id            UUID           NOT NULL UNIQUE DEFAULT gen_random_uuid(),
    listing_id           BIGINT         NOT NULL UNIQUE REFERENCES product_listings (id) ON DELETE CASCADE,
    quantity_on_hand     NUMERIC(14, 3) NOT NULL DEFAULT 0 CHECK (quantity_on_hand >= 0),
    quantity_reserved    NUMERIC(14, 3) NOT NULL DEFAULT 0 CHECK (quantity_reserved >= 0),
    low_stock_threshold  NUMERIC(12, 3) NOT NULL DEFAULT 0 CHECK (low_stock_threshold >= 0),
    version              BIGINT         NOT NULL DEFAULT 0,
    created_at           TIMESTAMPTZ    NOT NULL DEFAULT now(),
    updated_at           TIMESTAMPTZ    NOT NULL DEFAULT now(),
    CHECK (quantity_reserved <= quantity_on_hand)
);

CREATE TABLE inventory_movements (
    id             BIGSERIAL PRIMARY KEY,
    listing_id     BIGINT         NOT NULL REFERENCES product_listings (id) ON DELETE CASCADE,
    movement_type  VARCHAR(20)    NOT NULL
                   CHECK (movement_type IN ('HARVEST', 'ADJUSTMENT', 'RESERVATION', 'RELEASE', 'SALE')),
    quantity_delta NUMERIC(14, 3) NOT NULL,
    reference_type VARCHAR(40),
    reference_id   BIGINT,
    note           VARCHAR(255),
    created_by     BIGINT REFERENCES users (id) ON DELETE SET NULL,
    created_at     TIMESTAMPTZ    NOT NULL DEFAULT now()
);
CREATE INDEX idx_movements_listing ON inventory_movements (listing_id, created_at DESC);

-- ---------------------------------------------------------------------
-- F. Shopping cart and orders
-- ---------------------------------------------------------------------
CREATE TABLE shopping_carts (
    id         BIGSERIAL PRIMARY KEY,
    public_id  UUID        NOT NULL UNIQUE DEFAULT gen_random_uuid(),
    buyer_id   BIGINT      NOT NULL UNIQUE REFERENCES buyer_profiles (id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE cart_items (
    id         BIGSERIAL PRIMARY KEY,
    public_id  UUID           NOT NULL UNIQUE DEFAULT gen_random_uuid(),
    cart_id    BIGINT         NOT NULL REFERENCES shopping_carts (id) ON DELETE CASCADE,
    listing_id BIGINT         NOT NULL REFERENCES product_listings (id) ON DELETE CASCADE,
    quantity   NUMERIC(12, 3) NOT NULL CHECK (quantity > 0),
    created_at TIMESTAMPTZ    NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ    NOT NULL DEFAULT now(),
    UNIQUE (cart_id, listing_id)
);

CREATE TABLE orders (
    id                 BIGSERIAL PRIMARY KEY,
    public_id          UUID           NOT NULL UNIQUE DEFAULT gen_random_uuid(),
    order_number       VARCHAR(30)    NOT NULL UNIQUE,
    buyer_id           BIGINT         NOT NULL REFERENCES buyer_profiles (id) ON DELETE RESTRICT,
    status             VARCHAR(30)    NOT NULL DEFAULT 'PLACED'
                       CHECK (status IN ('PLACED', 'PROCESSING', 'PARTIALLY_FULFILLED', 'COMPLETED', 'CANCELLED')),
    subtotal           NUMERIC(14, 2) NOT NULL CHECK (subtotal >= 0),
    delivery_fee       NUMERIC(14, 2) NOT NULL DEFAULT 0 CHECK (delivery_fee >= 0),
    tax_amount         NUMERIC(14, 2) NOT NULL DEFAULT 0 CHECK (tax_amount >= 0),
    total_amount       NUMERIC(14, 2) NOT NULL CHECK (total_amount >= 0),
    currency           CHAR(3)        NOT NULL DEFAULT 'RWF',
    delivery_recipient VARCHAR(120)   NOT NULL,
    delivery_phone     VARCHAR(30)    NOT NULL,
    delivery_address   VARCHAR(500)   NOT NULL,
    delivery_district  VARCHAR(80)    NOT NULL,
    notes              VARCHAR(500),
    idempotency_key    UUID           UNIQUE,
    placed_at          TIMESTAMPTZ    NOT NULL DEFAULT now(),
    updated_at         TIMESTAMPTZ    NOT NULL DEFAULT now()
);
CREATE INDEX idx_orders_buyer ON orders (buyer_id);
CREATE INDEX idx_orders_status ON orders (status);
CREATE INDEX idx_orders_placed_at ON orders (placed_at DESC);

CREATE TABLE supplier_orders (
    id                    BIGSERIAL PRIMARY KEY,
    public_id             UUID           NOT NULL UNIQUE DEFAULT gen_random_uuid(),
    supplier_order_number VARCHAR(40)    NOT NULL UNIQUE,
    order_id              BIGINT         NOT NULL REFERENCES orders (id) ON DELETE CASCADE,
    farmer_id             BIGINT         NOT NULL REFERENCES farmer_profiles (id) ON DELETE RESTRICT,
    status                VARCHAR(30)    NOT NULL DEFAULT 'PENDING_CONFIRMATION'
                          CHECK (status IN ('PENDING_CONFIRMATION', 'CONFIRMED', 'PREPARING',
                                            'SHIPPED', 'DELIVERED', 'REJECTED', 'CANCELLED')),
    subtotal              NUMERIC(14, 2) NOT NULL CHECK (subtotal >= 0),
    rejection_reason      VARCHAR(255),
    created_at            TIMESTAMPTZ    NOT NULL DEFAULT now(),
    updated_at            TIMESTAMPTZ    NOT NULL DEFAULT now()
);
CREATE INDEX idx_supplier_orders_order ON supplier_orders (order_id);
CREATE INDEX idx_supplier_orders_farmer ON supplier_orders (farmer_id, status);

CREATE TABLE order_items (
    id                BIGSERIAL PRIMARY KEY,
    public_id         UUID           NOT NULL UNIQUE DEFAULT gen_random_uuid(),
    order_id          BIGINT         NOT NULL REFERENCES orders (id) ON DELETE CASCADE,
    supplier_order_id BIGINT         NOT NULL REFERENCES supplier_orders (id) ON DELETE CASCADE,
    listing_id        BIGINT         NOT NULL REFERENCES product_listings (id) ON DELETE RESTRICT,
    product_name      VARCHAR(200)   NOT NULL,
    farm_name         VARCHAR(150)   NOT NULL,
    unit_code         VARCHAR(20)    NOT NULL,
    quantity          NUMERIC(12, 3) NOT NULL CHECK (quantity > 0),
    unit_price        NUMERIC(14, 2) NOT NULL CHECK (unit_price > 0),
    line_total        NUMERIC(14, 2) NOT NULL CHECK (line_total > 0),
    created_at        TIMESTAMPTZ    NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ    NOT NULL DEFAULT now()
);
CREATE INDEX idx_order_items_order ON order_items (order_id);
CREATE INDEX idx_order_items_supplier ON order_items (supplier_order_id);

CREATE TABLE inventory_reservations (
    id            BIGSERIAL PRIMARY KEY,
    public_id     UUID           NOT NULL UNIQUE DEFAULT gen_random_uuid(),
    inventory_id  BIGINT         NOT NULL REFERENCES inventory (id) ON DELETE CASCADE,
    order_item_id BIGINT         NOT NULL REFERENCES order_items (id) ON DELETE CASCADE,
    quantity      NUMERIC(12, 3) NOT NULL CHECK (quantity > 0),
    status        VARCHAR(20)    NOT NULL DEFAULT 'ACTIVE'
                  CHECK (status IN ('ACTIVE', 'RELEASED', 'CONFIRMED')),
    released_at   TIMESTAMPTZ,
    created_at    TIMESTAMPTZ    NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ    NOT NULL DEFAULT now()
);
CREATE INDEX idx_reservations_item ON inventory_reservations (order_item_id);

CREATE TABLE order_status_history (
    id          BIGSERIAL PRIMARY KEY,
    entity_type VARCHAR(30) NOT NULL,
    entity_id   VARCHAR(60) NOT NULL,
    from_status VARCHAR(30),
    to_status   VARCHAR(30) NOT NULL,
    note        VARCHAR(255),
    actor_id    BIGINT REFERENCES users (id) ON DELETE SET NULL,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_status_history_entity ON order_status_history (entity_type, entity_id);

-- ---------------------------------------------------------------------
-- G. Logistics
-- ---------------------------------------------------------------------
CREATE TABLE shipments (
    id                      BIGSERIAL PRIMARY KEY,
    public_id               UUID         NOT NULL UNIQUE DEFAULT gen_random_uuid(),
    tracking_number         VARCHAR(40)  NOT NULL UNIQUE,
    supplier_order_id       BIGINT       NOT NULL UNIQUE REFERENCES supplier_orders (id) ON DELETE CASCADE,
    logistics_provider      VARCHAR(150) NOT NULL,
    driver_name             VARCHAR(120),
    driver_phone            VARCHAR(30),
    status                  VARCHAR(20)  NOT NULL DEFAULT 'CREATED'
                            CHECK (status IN ('CREATED', 'PICKED_UP', 'IN_TRANSIT', 'DELIVERED', 'FAILED')),
    pickup_address          VARCHAR(255),
    delivery_address        VARCHAR(500) NOT NULL,
    estimated_delivery_date DATE,
    delivered_at            TIMESTAMPTZ,
    created_at              TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at              TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX idx_shipments_status ON shipments (status);

CREATE TABLE shipment_tracking_events (
    id          BIGSERIAL PRIMARY KEY,
    shipment_id BIGINT       NOT NULL REFERENCES shipments (id) ON DELETE CASCADE,
    status      VARCHAR(20)  NOT NULL,
    description VARCHAR(255),
    location    VARCHAR(150),
    occurred_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX idx_tracking_shipment ON shipment_tracking_events (shipment_id, occurred_at);

-- ---------------------------------------------------------------------
-- H. Communication and engagement
-- ---------------------------------------------------------------------
CREATE TABLE notifications (
    id         BIGSERIAL PRIMARY KEY,
    public_id  UUID         NOT NULL UNIQUE DEFAULT gen_random_uuid(),
    user_id    BIGINT       NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    title      VARCHAR(150) NOT NULL,
    message    VARCHAR(500) NOT NULL,
    type       VARCHAR(40)  NOT NULL,
    is_read    BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX idx_notifications_user ON notifications (user_id, is_read, created_at DESC);
