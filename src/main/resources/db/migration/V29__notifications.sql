CREATE TABLE IF NOT EXISTS public.notifications (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES public.users(id) ON DELETE CASCADE,
    type VARCHAR(30) NOT NULL,
    title VARCHAR(200),
    body VARCHAR(1000),
    link VARCHAR(500),
    event_key VARCHAR(200),
    read_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX IF NOT EXISTS idx_notifications_user_created ON public.notifications (user_id, created_at DESC);
CREATE UNIQUE INDEX IF NOT EXISTS uq_notifications_user_event ON public.notifications (user_id, event_key) WHERE event_key IS NOT NULL;

CREATE TABLE IF NOT EXISTS public.push_subscriptions (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES public.users(id) ON DELETE CASCADE,
    endpoint VARCHAR(1000) NOT NULL UNIQUE,
    p256dh VARCHAR(255) NOT NULL,
    auth VARCHAR(255) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX IF NOT EXISTS idx_push_subscriptions_user ON public.push_subscriptions (user_id);

UPDATE chat_messages SET type = 'marker'
 WHERE type = 'system' AND (data LIKE '%"eventKey":"offer:%' OR data LIKE '%"eventKey":"counter-offer:%'
   OR data LIKE '%"eventKey":"counter-offer-accepted:%' OR data LIKE '%"eventKey":"offer-ended:%'
   OR data LIKE '%"eventKey":"invitation-accepted:%');
UPDATE chat_messages SET read_at = now() WHERE type = 'system' AND read_at IS NULL;
