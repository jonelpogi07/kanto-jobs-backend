-- Remove Tricycle/TODA/Pasakay and Pabili: purge their rows (tricycle gigs, pabili orders, reports, reviews,
-- chat, notifications), then drop the tables and columns. The coin ledger stays (only unlinked from deleted
-- gigs). Merchant orders and Partner Riders are untouched. Idempotent: safe to run twice.
DO $$
DECLARE
    old_jobs BIGINT[];
    old_apps BIGINT[];
    old_reports BIGINT[];
    old_pabili BIGINT[];
    pabili_threads BIGINT[];
BEGIN
    -- 1. Tricycle gigs (job_posts.tricycle_mode IS NOT NULL) and their children.
    IF EXISTS (SELECT 1 FROM information_schema.columns
               WHERE table_schema = 'public' AND table_name = 'job_posts' AND column_name = 'tricycle_mode') THEN
        SELECT COALESCE(array_agg(id), '{}') INTO old_jobs FROM public.job_posts WHERE tricycle_mode IS NOT NULL;

        IF to_regclass('public.applications') IS NOT NULL THEN
            SELECT COALESCE(array_agg(id), '{}') INTO old_apps FROM public.applications WHERE job_id = ANY(old_jobs);
        ELSE
            old_apps := '{}';
        END IF;

        IF to_regclass('public.reports') IS NOT NULL THEN
            SELECT COALESCE(array_agg(id), '{}') INTO old_reports FROM public.reports
                WHERE job_id = ANY(old_jobs) OR application_id = ANY(old_apps)
                   OR (target_kind = 'GIG' AND target_id = ANY(old_jobs));
            IF to_regclass('public.appeal_evidence') IS NOT NULL AND to_regclass('public.appeals') IS NOT NULL THEN
                DELETE FROM public.appeal_evidence WHERE appeal_id IN (SELECT id FROM public.appeals WHERE report_id = ANY(old_reports));
            END IF;
            IF to_regclass('public.appeals') IS NOT NULL THEN
                DELETE FROM public.appeals WHERE report_id = ANY(old_reports);
            END IF;
            DELETE FROM public.reports WHERE id = ANY(old_reports);
        END IF;

        IF to_regclass('public.reviews') IS NOT NULL THEN
            DELETE FROM public.reviews WHERE (work_type IN ('STANDARD', 'DIRECT_BOOKING') AND work_id = ANY(old_jobs))
                OR (work_type = 'INVITE' AND work_id = ANY(old_apps));
        END IF;

        -- Application threads use the application id; gig system threads use -(1_000_000_000 + job id).
        IF to_regclass('public.chat_messages') IS NOT NULL THEN
            DELETE FROM public.chat_messages WHERE thread_id = ANY(old_apps)
                OR thread_id = ANY(ARRAY(SELECT -(1000000000 + j) FROM unnest(old_jobs) AS j));
        END IF;

        -- Notifications that deep-link to a deleted gig (/jobs/ID or /jobs/ID/...).
        IF to_regclass('public.notifications') IS NOT NULL THEN
            DELETE FROM public.notifications n WHERE EXISTS (
                SELECT 1 FROM unnest(old_jobs) AS j
                WHERE n.link = '/jobs/' || j OR n.link LIKE '/jobs/' || j || '/%');
        END IF;

        IF to_regclass('public.gig_coin_transactions') IS NOT NULL THEN
            UPDATE public.gig_coin_transactions SET job_id = NULL WHERE job_id = ANY(old_jobs);
        END IF;

        IF to_regclass('public.applications') IS NOT NULL THEN
            DELETE FROM public.applications WHERE id = ANY(old_apps);
        END IF;
        IF to_regclass('public.job_post_payment_methods') IS NOT NULL THEN
            DELETE FROM public.job_post_payment_methods WHERE job_post_id = ANY(old_jobs);
        END IF;
        IF to_regclass('public.job_post_images') IS NOT NULL THEN
            DELETE FROM public.job_post_images WHERE job_post_id = ANY(old_jobs);
        END IF;
        IF to_regclass('public.job_order_items') IS NOT NULL THEN
            DELETE FROM public.job_order_items WHERE job_id = ANY(old_jobs);
        END IF;
        IF to_regclass('public.job_dispatch_attempts') IS NOT NULL THEN
            DELETE FROM public.job_dispatch_attempts WHERE job_id = ANY(old_jobs);
        END IF;
        DELETE FROM public.job_posts WHERE id = ANY(old_jobs);
    END IF;

    -- 2. Pabili orders: threads are -(4_000_000_000 + order id).
    IF to_regclass('public.pabili_orders') IS NOT NULL THEN
        SELECT COALESCE(array_agg(id), '{}') INTO old_pabili FROM public.pabili_orders;
        pabili_threads := ARRAY(SELECT -(4000000000 + p) FROM unnest(old_pabili) AS p);

        IF to_regclass('public.reports') IS NOT NULL THEN
            SELECT COALESCE(array_agg(id), '{}') INTO old_reports FROM public.reports
                WHERE target_kind = 'PABILI_ORDER' OR chat_thread_id = ANY(pabili_threads);
            IF to_regclass('public.appeal_evidence') IS NOT NULL AND to_regclass('public.appeals') IS NOT NULL THEN
                DELETE FROM public.appeal_evidence WHERE appeal_id IN (SELECT id FROM public.appeals WHERE report_id = ANY(old_reports));
            END IF;
            IF to_regclass('public.appeals') IS NOT NULL THEN
                DELETE FROM public.appeals WHERE report_id = ANY(old_reports);
            END IF;
            DELETE FROM public.reports WHERE id = ANY(old_reports);
        END IF;
        IF to_regclass('public.reviews') IS NOT NULL THEN
            DELETE FROM public.reviews WHERE work_type = 'PABILI';
        END IF;
        IF to_regclass('public.chat_messages') IS NOT NULL THEN
            DELETE FROM public.chat_messages WHERE thread_id = ANY(pabili_threads);
        END IF;
        IF to_regclass('public.notifications') IS NOT NULL THEN
            DELETE FROM public.notifications WHERE link LIKE '/pabili/%';
        END IF;
        IF to_regclass('public.pabili_order_items') IS NOT NULL THEN
            DROP TABLE public.pabili_order_items;
        END IF;
        DROP TABLE public.pabili_orders;
    END IF;

    -- 3. Tricycle/TODA tables. job_posts.dispatch_toda_id (FK to todas) goes first, in step 4.
    DROP TABLE IF EXISTS public.job_dispatch_attempts;
    DROP TABLE IF EXISTS public.tricycle_drivers;

    -- 4. job_posts: drop the tricycle columns (also removes the FK and their indexes), then todas.
    IF to_regclass('public.job_posts') IS NOT NULL THEN
        ALTER TABLE public.job_posts DROP CONSTRAINT IF EXISTS job_posts_tricycle_mode_check;
        ALTER TABLE public.job_posts DROP CONSTRAINT IF EXISTS job_posts_dispatch_stage_check;
        DROP INDEX IF EXISTS public.idx_job_tricycle_feed;
        DROP INDEX IF EXISTS public.idx_job_dispatch_due;
        ALTER TABLE public.job_posts
            DROP COLUMN IF EXISTS tricycle_mode,
            DROP COLUMN IF EXISTS pickup_lat,
            DROP COLUMN IF EXISTS pickup_lng,
            DROP COLUMN IF EXISTS pickup_label,
            DROP COLUMN IF EXISTS pickup_barangay,
            DROP COLUMN IF EXISTS pickup_city,
            DROP COLUMN IF EXISTS dropoff_lat,
            DROP COLUMN IF EXISTS dropoff_lng,
            DROP COLUMN IF EXISTS dropoff_label,
            DROP COLUMN IF EXISTS dropoff_barangay,
            DROP COLUMN IF EXISTS dropoff_city,
            DROP COLUMN IF EXISTS dispatch_stage,
            DROP COLUMN IF EXISTS dispatch_toda_id,
            DROP COLUMN IF EXISTS dispatch_expires_at;
    END IF;
    DROP TABLE IF EXISTS public.todas;

    -- 5. system_settings: tricycle knobs.
    IF to_regclass('public.system_settings') IS NOT NULL THEN
        ALTER TABLE public.system_settings DROP CONSTRAINT IF EXISTS ck_tricycle_fee_min;
        ALTER TABLE public.system_settings
            DROP COLUMN IF EXISTS tricycle_enabled,
            DROP COLUMN IF EXISTS tricycle_screening_unlock_cost,
            DROP COLUMN IF EXISTS tricycle_dispatch_minutes,
            DROP COLUMN IF EXISTS tricycle_max_radius_km;
    END IF;

    -- 6. The work_type enum shrank (PABILI removed); Hibernate may regenerate the check.
    IF to_regclass('public.reviews') IS NOT NULL THEN
        ALTER TABLE public.reviews DROP CONSTRAINT IF EXISTS reviews_work_type_check;
    END IF;
END $$;
