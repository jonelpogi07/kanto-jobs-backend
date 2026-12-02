DO $$
BEGIN
    -- GigCoins are now shared from the owner's User.gigCoins balance; the per-profile balance columns are obsolete.
    IF to_regclass('public.merchants') IS NOT NULL THEN
        ALTER TABLE public.merchants DROP COLUMN IF EXISTS gig_coins_balance;
    END IF;

    IF to_regclass('public.service_providers') IS NOT NULL THEN
        ALTER TABLE public.service_providers DROP COLUMN IF EXISTS gig_coins_balance;
    END IF;
END
$$;