-- Tricycle pins carry the barangay/city the client chose. Idempotent: ddl-auto=update also runs.
ALTER TABLE job_posts ADD COLUMN IF NOT EXISTS pickup_barangay VARCHAR(100);
ALTER TABLE job_posts ADD COLUMN IF NOT EXISTS pickup_city VARCHAR(100);
ALTER TABLE job_posts ADD COLUMN IF NOT EXISTS dropoff_barangay VARCHAR(100);
ALTER TABLE job_posts ADD COLUMN IF NOT EXISTS dropoff_city VARCHAR(100);
