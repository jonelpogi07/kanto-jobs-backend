DO $$
BEGIN
    -- Remove the global Merchant/Service gig post cost; post cost is now configured per merchant / per service provider.
    IF to_regclass('public.system_settings') IS NOT NULL THEN
        ALTER TABLE public.system_settings DROP COLUMN IF EXISTS merchant_service_gig_post_cost;
    END IF;

    -- Per-merchant gig post cost override (NULL = fall back to the standard gig post cost).
    IF to_regclass('public.merchants') IS NOT NULL THEN
        ALTER TABLE public.merchants ADD COLUMN IF NOT EXISTS gig_post_cost INTEGER;
    END IF;

    -- Per-service-provider gig post cost override (NULL = fall back to the standard gig post cost).
    IF to_regclass('public.service_providers') IS NOT NULL THEN
        ALTER TABLE public.service_providers ADD COLUMN IF NOT EXISTS gig_post_cost INTEGER;
    END IF;

    -- Record the GigCoins actually charged to post each gig so cancellations refund the exact amount.
    IF to_regclass('public.job_posts') IS NOT NULL THEN
        ALTER TABLE public.job_posts ADD COLUMN IF NOT EXISTS gig_post_cost INTEGER;
    END IF;
END
$$;