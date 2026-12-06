DO $$
BEGIN
    -- Minimum peso amount a client may set when posting a gig (admin-configurable).
    IF to_regclass('public.system_settings') IS NOT NULL THEN
        ALTER TABLE public.system_settings
            ADD COLUMN IF NOT EXISTS min_gig_rate INTEGER NOT NULL DEFAULT 20;
    END IF;
END
$$;
