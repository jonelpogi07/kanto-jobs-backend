-- Counter offers on stay requests. Idempotent: ddl-auto=update also runs.
ALTER TABLE stay_bookings ADD COLUMN IF NOT EXISTS counter_total DOUBLE PRECISION;
ALTER TABLE stay_bookings ADD COLUMN IF NOT EXISTS counter_party VARCHAR(10);
ALTER TABLE stay_bookings ADD COLUMN IF NOT EXISTS counter_round INTEGER NOT NULL DEFAULT 0;
ALTER TABLE stay_bookings ADD COLUMN IF NOT EXISTS original_total DOUBLE PRECISION;
UPDATE stay_bookings SET original_total = total_price WHERE original_total IS NULL;
