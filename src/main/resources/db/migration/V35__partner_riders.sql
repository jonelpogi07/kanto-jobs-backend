CREATE TABLE IF NOT EXISTS public.partner_riders (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES public.users(id),
    status VARCHAR(16) NOT NULL DEFAULT 'PENDING_ADMIN',
    valid_id_url VARCHAR(1000) NOT NULL,
    vehicle_type VARCHAR(16) NOT NULL,
    plate_number VARCHAR(12),
    gcash_account_name VARCHAR(100) NOT NULL,
    gcash_number VARCHAR(20) NOT NULL,
    gcash_qr_url VARCHAR(1000) NOT NULL,
    is_available BOOLEAN NOT NULL DEFAULT FALSE,
    last_lat DOUBLE PRECISION,
    last_lng DOUBLE PRECISION,
    location_updated_at TIMESTAMP,
    admin_note VARCHAR(500),
    reviewed_by BIGINT,
    reviewed_at TIMESTAMP,
    created_at TIMESTAMP,
    updated_at TIMESTAMP,
    CONSTRAINT uk_partner_rider_user UNIQUE (user_id)
);
CREATE INDEX IF NOT EXISTS idx_partner_rider_status ON public.partner_riders (status);
