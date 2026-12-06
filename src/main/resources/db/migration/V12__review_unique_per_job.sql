DO $$
BEGIN
    IF to_regclass('public.reviews') IS NOT NULL THEN
        IF EXISTS (
            SELECT 1 FROM public.reviews
            GROUP BY job_id, reviewer_id
            HAVING COUNT(*) > 1
        ) THEN
            RAISE NOTICE 'Duplicate reviews exist; ux_review_job_reviewer not created.';
        ELSE
            CREATE UNIQUE INDEX IF NOT EXISTS ux_review_job_reviewer
                ON public.reviews (job_id, reviewer_id);
        END IF;
    END IF;
END
$$;
