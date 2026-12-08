-- Tricycle feature (spec 2026-12-09-tricycle-design.md section 4). Idempotent: ddl-auto=update also runs.

-- 4.1 Location columns
ALTER TABLE public.users             ADD COLUMN IF NOT EXISTS home_lat DOUBLE PRECISION, ADD COLUMN IF NOT EXISTS home_lng DOUBLE PRECISION;
ALTER TABLE public.merchants         ADD COLUMN IF NOT EXISTS lat DOUBLE PRECISION, ADD COLUMN IF NOT EXISTS lng DOUBLE PRECISION;
ALTER TABLE public.service_providers ADD COLUMN IF NOT EXISTS lat DOUBLE PRECISION, ADD COLUMN IF NOT EXISTS lng DOUBLE PRECISION;

-- 4.2 todas
CREATE TABLE IF NOT EXISTS public.todas (
  id BIGSERIAL PRIMARY KEY,
  president_id BIGINT NOT NULL REFERENCES public.users(id) ON DELETE CASCADE,
  name VARCHAR(120) NOT NULL,
  barangay VARCHAR(120) NOT NULL,
  city VARCHAR(120) NOT NULL,
  lat DOUBLE PRECISION NOT NULL,
  lng DOUBLE PRECISION NOT NULL,
  ltfrb_permit_number VARCHAR(60) NOT NULL,
  ltfrb_permit_url VARCHAR(1000) NOT NULL,
  status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
  rejection_reason VARCHAR(500),
  reviewed_by VARCHAR(255),
  reviewed_at TIMESTAMP,
  created_at TIMESTAMP,
  updated_at TIMESTAMP,
  CONSTRAINT uk_toda_president UNIQUE (president_id)
);
CREATE INDEX IF NOT EXISTS idx_toda_status ON public.todas (status);
CREATE UNIQUE INDEX IF NOT EXISTS uk_toda_name_city ON public.todas (LOWER(name), LOWER(city));

-- 4.3 tricycle_drivers
CREATE TABLE IF NOT EXISTS public.tricycle_drivers (
  id BIGSERIAL PRIMARY KEY,
  user_id BIGINT NOT NULL REFERENCES public.users(id) ON DELETE CASCADE,
  toda_id BIGINT NOT NULL REFERENCES public.todas(id),
  license_number VARCHAR(40) NOT NULL,
  license_url VARCHAR(1000) NOT NULL,
  plate_number VARCHAR(12) NOT NULL,
  body_number VARCHAR(12) NOT NULL,
  status VARCHAR(16) NOT NULL DEFAULT 'PENDING_TODA',
  rejected_by VARCHAR(8),
  rejection_reason VARCHAR(500),
  toda_reviewed_at TIMESTAMP,
  admin_reviewed_at TIMESTAMP,
  admin_reviewed_by VARCHAR(255),
  created_at TIMESTAMP,
  updated_at TIMESTAMP,
  CONSTRAINT uk_driver_user UNIQUE (user_id)
);
CREATE INDEX IF NOT EXISTS idx_driver_toda_status ON public.tricycle_drivers (toda_id, status);
CREATE UNIQUE INDEX IF NOT EXISTS uk_driver_toda_body ON public.tricycle_drivers (toda_id, body_number) WHERE status <> 'REJECTED';
CREATE UNIQUE INDEX IF NOT EXISTS uk_driver_plate ON public.tricycle_drivers (plate_number) WHERE status <> 'REJECTED';

-- 4.4 job_posts additions
ALTER TABLE public.job_posts
  ADD COLUMN IF NOT EXISTS tricycle_mode VARCHAR(16),
  ADD COLUMN IF NOT EXISTS pickup_lat DOUBLE PRECISION,
  ADD COLUMN IF NOT EXISTS pickup_lng DOUBLE PRECISION,
  ADD COLUMN IF NOT EXISTS pickup_label VARCHAR(255),
  ADD COLUMN IF NOT EXISTS dropoff_lat DOUBLE PRECISION,
  ADD COLUMN IF NOT EXISTS dropoff_lng DOUBLE PRECISION,
  ADD COLUMN IF NOT EXISTS dropoff_label VARCHAR(255),
  ADD COLUMN IF NOT EXISTS dispatch_stage VARCHAR(16),
  ADD COLUMN IF NOT EXISTS dispatch_toda_id BIGINT REFERENCES public.todas(id),
  ADD COLUMN IF NOT EXISTS dispatch_expires_at TIMESTAMP;
CREATE INDEX IF NOT EXISTS idx_job_tricycle_feed ON public.job_posts (tricycle_mode, status, dispatch_toda_id);
CREATE INDEX IF NOT EXISTS idx_job_dispatch_due  ON public.job_posts (dispatch_stage, dispatch_expires_at);

-- offered_at has a default because the JPA element collection does not write it
CREATE TABLE IF NOT EXISTS public.job_dispatch_attempts (
  job_id  BIGINT NOT NULL REFERENCES public.job_posts(id) ON DELETE CASCADE,
  toda_id BIGINT NOT NULL REFERENCES public.todas(id),
  offered_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (job_id, toda_id)
);

-- 4.5 system_settings additions
ALTER TABLE public.system_settings
  ADD COLUMN IF NOT EXISTS tricycle_enabled BOOLEAN NOT NULL DEFAULT TRUE,
  ADD COLUMN IF NOT EXISTS tricycle_screening_unlock_cost INTEGER NOT NULL DEFAULT 10,
  ADD COLUMN IF NOT EXISTS tricycle_dispatch_minutes INTEGER NOT NULL DEFAULT 2,
  ADD COLUMN IF NOT EXISTS tricycle_max_radius_km DOUBLE PRECISION NOT NULL DEFAULT 10;
ALTER TABLE public.system_settings DROP CONSTRAINT IF EXISTS ck_tricycle_fee_min;
ALTER TABLE public.system_settings ADD CONSTRAINT ck_tricycle_fee_min CHECK (tricycle_screening_unlock_cost >= 10);

-- 4.6 Data cleanup
DELETE FROM public.gigster_services WHERE skill = 'ERRANDS_DELIVERY';
