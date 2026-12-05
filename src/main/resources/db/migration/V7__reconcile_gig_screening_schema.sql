DO $$
BEGIN
    IF to_regclass('public.job_posts') IS NOT NULL THEN
        ALTER TABLE public.job_posts
            ADD COLUMN IF NOT EXISTS is_screened BOOLEAN NOT NULL DEFAULT FALSE,
            ADD COLUMN IF NOT EXISTS screening_unlocked_at TIMESTAMP,
            ADD COLUMN IF NOT EXISTS screening_fee_paid INTEGER;

        UPDATE public.job_posts
        SET is_screened = TRUE,
            screening_unlocked_at = COALESCE(updated_at, created_at, CURRENT_TIMESTAMP)
        WHERE source_type = 'SERVICE'
           OR status IN ('IN_PROGRESS', 'COMPLETED')
           OR accepted_application_id IS NOT NULL;

        IF to_regclass('public.applications') IS NOT NULL THEN
            UPDATE public.job_posts AS job
            SET is_screened = TRUE,
                screening_unlocked_at = COALESCE(job.screening_unlocked_at, job.updated_at, job.created_at, CURRENT_TIMESTAMP)
            WHERE EXISTS (
                SELECT 1
                FROM public.applications AS application
                WHERE application.job_id = job.id
                  AND application.status IN ('SCREENING', 'ACCEPTED')
            );
        END IF;
    END IF;

    IF to_regclass('public.system_settings') IS NOT NULL THEN
        ALTER TABLE public.system_settings
            ADD COLUMN IF NOT EXISTS standard_screening_unlock_cost INTEGER NOT NULL DEFAULT 25;
        UPDATE public.system_settings
        SET standard_screening_unlock_cost = 25
        WHERE standard_screening_unlock_cost IS NULL;
    END IF;

    IF to_regclass('public.merchants') IS NOT NULL THEN
        ALTER TABLE public.merchants
            ADD COLUMN IF NOT EXISTS screening_unlock_cost INTEGER;
    END IF;

    IF to_regclass('public.gig_coin_transactions') IS NOT NULL THEN
        ALTER TABLE public.gig_coin_transactions
            DROP CONSTRAINT IF EXISTS gig_coin_transactions_type_check;
        ALTER TABLE public.gig_coin_transactions
            ADD CONSTRAINT gig_coin_transactions_type_check
            CHECK (type IN (
                'SIGNUP_BONUS',
                'STANDARD_GIG_POST',
                'MERCHANT_GIG_POST',
                'SERVICE_GIG_POST',
                'GIG_CANCEL_REFUND',
                'COMPLETION_DEDUCTION_MERCHANT',
                'COMPLETION_DEDUCTION_SERVICE',
                'ADMIN_ADJUSTMENT',
                'REPORT_REFUND',
                'SCREENING_FEE'
            ));
    END IF;
END
$$;
