-- Starts the 6 h inbox auto-close clock for rejected/withdrawn applications. Idempotent: ddl-auto=update also runs.
ALTER TABLE applications ADD COLUMN IF NOT EXISTS status_changed_at TIMESTAMP;
