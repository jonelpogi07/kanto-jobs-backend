DO $$
BEGIN
    IF to_regclass('public.merchants') IS NOT NULL THEN
        CREATE TABLE IF NOT EXISTS public.merchant_categories (
            merchant_id BIGINT NOT NULL REFERENCES public.merchants(id) ON DELETE CASCADE,
            category VARCHAR(30) NOT NULL,
            PRIMARY KEY (merchant_id, category)
        );

        INSERT INTO public.merchant_categories (merchant_id, category)
        SELECT id, category
        FROM public.merchants
        WHERE category IS NOT NULL
        ON CONFLICT DO NOTHING;
    END IF;
END
$$;
