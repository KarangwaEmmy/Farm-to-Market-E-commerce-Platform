-- =====================================================================
-- Align order tables with BaseEntity auditing columns.
-- supplier_orders already carries created_at in the initial schema.
-- =====================================================================

ALTER TABLE orders ADD COLUMN IF NOT EXISTS created_at TIMESTAMPTZ NOT NULL DEFAULT now();
CREATE INDEX IF NOT EXISTS idx_orders_created_at ON orders (created_at);
