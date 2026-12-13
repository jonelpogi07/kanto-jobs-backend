-- Rider delivery history: lookups by rider and close time. Idempotent: ddl-auto=update also runs.
CREATE INDEX IF NOT EXISTS idx_merchant_orders_rider_delivered ON merchant_orders (rider_id, delivered_at);
