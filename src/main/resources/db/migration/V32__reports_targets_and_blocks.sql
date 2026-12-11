-- User/listing reports and user blocks.
ALTER TABLE public.reports ADD COLUMN IF NOT EXISTS target_kind VARCHAR(16);
ALTER TABLE public.reports ADD COLUMN IF NOT EXISTS target_id BIGINT;

CREATE TABLE IF NOT EXISTS public.user_blocks (
    id BIGSERIAL PRIMARY KEY,
    blocker_id BIGINT NOT NULL REFERENCES public.users(id) ON DELETE CASCADE,
    blocked_id BIGINT NOT NULL REFERENCES public.users(id) ON DELETE CASCADE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_user_blocks_pair UNIQUE (blocker_id, blocked_id)
);
CREATE INDEX IF NOT EXISTS idx_user_blocks_blocked ON public.user_blocks (blocked_id);
CREATE INDEX IF NOT EXISTS idx_reports_target ON public.reports (target_kind, target_id);
