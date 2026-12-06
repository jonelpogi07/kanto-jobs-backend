CREATE TABLE IF NOT EXISTS public.admin_actions (
    id BIGSERIAL PRIMARY KEY,
    actor VARCHAR(200) NOT NULL,
    action VARCHAR(80) NOT NULL,
    target_type VARCHAR(40),
    target_id BIGINT,
    details VARCHAR(2000),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_admin_actions_created
    ON public.admin_actions (created_at DESC);
