-- Guest opts in to price negotiation per stay booking. Idempotent: ddl-auto=update also runs.
ALTER TABLE stay_bookings ADD COLUMN IF NOT EXISTS negotiable BOOLEAN NOT NULL DEFAULT FALSE;
