-- reviews.work_type is VARCHAR(20); drop any Hibernate-generated enum check so MERCHANT_DELIVERY and PABILI are accepted.
DO $$
DECLARE c record;
BEGIN
    IF to_regclass('public.reviews') IS NOT NULL THEN
        FOR c IN
            SELECT conname FROM pg_constraint
            WHERE conrelid = 'public.reviews'::regclass AND contype = 'c'
              AND pg_get_constraintdef(oid) ILIKE '%work_type%'
        LOOP
            EXECUTE format('ALTER TABLE public.reviews DROP CONSTRAINT %I', c.conname);
        END LOOP;
    END IF;
END $$;
