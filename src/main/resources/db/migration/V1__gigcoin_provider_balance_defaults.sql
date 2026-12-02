DO $$
BEGIN
    IF to_regclass('public.merchants') IS NOT NULL THEN
        ALTER TABLE public.merchants
            ADD COLUMN IF NOT EXISTS completion_gig_coins_deduction INTEGER DEFAULT 0,
            ADD COLUMN IF NOT EXISTS gig_coins_balance INTEGER DEFAULT 0;

        UPDATE public.merchants
        SET completion_gig_coins_deduction = 0
        WHERE completion_gig_coins_deduction IS NULL;

        UPDATE public.merchants
        SET gig_coins_balance = 0
        WHERE gig_coins_balance IS NULL;

        ALTER TABLE public.merchants
            ALTER COLUMN completion_gig_coins_deduction SET DEFAULT 0,
            ALTER COLUMN completion_gig_coins_deduction SET NOT NULL,
            ALTER COLUMN gig_coins_balance SET DEFAULT 0,
            ALTER COLUMN gig_coins_balance SET NOT NULL;
    END IF;

    IF to_regclass('public.service_providers') IS NOT NULL THEN
        ALTER TABLE public.service_providers
            ADD COLUMN IF NOT EXISTS completion_gig_coins_deduction INTEGER DEFAULT 0,
            ADD COLUMN IF NOT EXISTS gig_coins_balance INTEGER DEFAULT 0;

        UPDATE public.service_providers
        SET completion_gig_coins_deduction = 0
        WHERE completion_gig_coins_deduction IS NULL;

        UPDATE public.service_providers
        SET gig_coins_balance = 0
        WHERE gig_coins_balance IS NULL;

        ALTER TABLE public.service_providers
            ALTER COLUMN completion_gig_coins_deduction SET DEFAULT 0,
            ALTER COLUMN completion_gig_coins_deduction SET NOT NULL,
            ALTER COLUMN gig_coins_balance SET DEFAULT 0,
            ALTER COLUMN gig_coins_balance SET NOT NULL;
    END IF;
END
$$;
