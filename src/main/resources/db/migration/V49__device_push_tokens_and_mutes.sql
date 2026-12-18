CREATE TABLE IF NOT EXISTS public.device_push_tokens (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES public.users(id) ON DELETE CASCADE,
    token VARCHAR(200) NOT NULL UNIQUE,
    platform VARCHAR(10) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_seen_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX IF NOT EXISTS idx_device_push_tokens_user ON public.device_push_tokens (user_id);

CREATE TABLE IF NOT EXISTS public.notification_mutes (
    user_id BIGINT NOT NULL REFERENCES public.users(id) ON DELETE CASCADE,
    category VARCHAR(30) NOT NULL,
    PRIMARY KEY (user_id, category)
);
