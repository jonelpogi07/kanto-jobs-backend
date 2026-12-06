DO $$
BEGIN
    -- Server-side exchange rate so the client cannot choose how many GigCoins a peso buys.
    IF to_regclass('public.system_settings') IS NOT NULL THEN
        ALTER TABLE public.system_settings
            ADD COLUMN IF NOT EXISTS gcash_gigcoins_per_php INTEGER NOT NULL DEFAULT 1;
    END IF;
END
$$;

-- One GCash payment must not fund two accounts. If legacy duplicates already exist the index is
-- skipped with a notice so the deploy still starts; clean them up, then recreate the index.
DO $$
BEGIN
    IF to_regclass('public.gigcoin_topup_requests') IS NOT NULL THEN
        IF EXISTS (
            SELECT 1 FROM public.gigcoin_topup_requests
            WHERE status IN ('PENDING', 'APPROVED')
            GROUP BY reference_number
            HAVING COUNT(*) > 1
        ) THEN
            RAISE NOTICE 'Duplicate active GCash references exist; ux_topup_reference_active not created.';
        ELSE
            CREATE UNIQUE INDEX IF NOT EXISTS ux_topup_reference_active
                ON public.gigcoin_topup_requests (reference_number)
                WHERE status IN ('PENDING', 'APPROVED');
        END IF;
    END IF;
END
$$;
