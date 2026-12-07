CREATE TABLE IF NOT EXISTS public.gigster_services (
    id BIGSERIAL PRIMARY KEY,
    owner_id BIGINT NOT NULL REFERENCES public.users (id) ON DELETE CASCADE,
    name VARCHAR(120) NOT NULL,
    description VARCHAR(1000),
    image VARCHAR(1000),
    rate DOUBLE PRECISION NOT NULL,
    estimated_duration VARCHAR(120),
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    sort_order INTEGER DEFAULT 0,
    created_at TIMESTAMP,
    updated_at TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_gigster_service_owner
    ON public.gigster_services (owner_id, is_active);

ALTER TABLE public.job_posts ADD COLUMN IF NOT EXISTS target_gigster_id BIGINT;
