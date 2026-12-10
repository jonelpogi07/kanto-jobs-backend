DO $$
BEGIN
    IF to_regclass('public.merchants') IS NOT NULL THEN
        CREATE TABLE IF NOT EXISTS public.merchant_categories (
            merchant_id BIGINT NOT NULL REFERENCES public.merchants(id) ON DELETE CASCADE,
            category VARCHAR(30) NOT NULL,
            PRIMARY KEY (merchant_id, category)
        );

        IF EXISTS (
            SELECT 1
            FROM information_schema.columns
            WHERE table_schema = 'public'
              AND table_name = 'merchants'
              AND column_name = 'category'
        ) THEN
            INSERT INTO public.merchant_categories (merchant_id, category)
            SELECT m.id, m.category
            FROM public.merchants m
            WHERE m.category IS NOT NULL
              AND NOT EXISTS (
                  SELECT 1
                  FROM public.merchant_categories mc
                  WHERE mc.merchant_id = m.id
                    AND mc.category = m.category
              )
            ON CONFLICT DO NOTHING;
        END IF;

        ALTER TABLE public.merchants DROP COLUMN IF EXISTS category;
    END IF;
END
$$;
