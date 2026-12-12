-- Partner Riders reset (testing phase, no data to keep): drop the admin-escrow merchant orders and the
-- tricycle PABILI/PADELIVER gigs. New merchant_orders columns and new tables come from ddl-auto=update
-- (see V33): this file only deletes and removes. Idempotent: safe to run twice.
DO $$
DECLARE
    old_jobs BIGINT[];
    old_apps BIGINT[];
    old_reports BIGINT[];
BEGIN
    IF to_regclass('public.job_posts') IS NOT NULL THEN
        SELECT COALESCE(array_agg(id), '{}') INTO old_jobs FROM public.job_posts
            WHERE tricycle_mode IN ('PABILI', 'PADELIVER') OR merchant_order_id IS NOT NULL;

        IF to_regclass('public.applications') IS NOT NULL THEN
            SELECT COALESCE(array_agg(id), '{}') INTO old_apps FROM public.applications WHERE job_id = ANY(old_jobs);
        ELSE
            old_apps := '{}';
        END IF;

        IF to_regclass('public.reports') IS NOT NULL THEN
            SELECT COALESCE(array_agg(id), '{}') INTO old_reports FROM public.reports
                WHERE job_id = ANY(old_jobs) OR application_id = ANY(old_apps);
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

        -- The coin ledger stays: only unlink it from the deleted gigs.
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

        ALTER TABLE public.job_posts DROP CONSTRAINT IF EXISTS job_posts_tricycle_mode_check;
    END IF;

    IF to_regclass('public.merchant_orders') IS NOT NULL THEN
        IF to_regclass('public.merchant_order_items') IS NOT NULL THEN
            DELETE FROM public.merchant_order_items;
        END IF;
        DELETE FROM public.merchant_orders;
        DROP TABLE IF EXISTS public.merchant_order_payment_methods;

        ALTER TABLE public.merchant_orders DROP CONSTRAINT IF EXISTS merchant_orders_status_check;
        DROP INDEX IF EXISTS public.idx_merchant_orders_gig;
        ALTER TABLE public.merchant_orders
            DROP COLUMN IF EXISTS timing,
            DROP COLUMN IF EXISTS scheduled_at,
            DROP COLUMN IF EXISTS estimated_duration,
            DROP COLUMN IF EXISTS rider_fee,
            DROP COLUMN IF EXISTS is_negotiable,
            DROP COLUMN IF EXISTS client_gcash_number,
            DROP COLUMN IF EXISTS payment_reviewed_by,
            DROP COLUMN IF EXISTS payment_reviewed_at,
            DROP COLUMN IF EXISTS admin_note,
            DROP COLUMN IF EXISTS rider_deadline,
            DROP COLUMN IF EXISTS out_for_delivery_at,
            DROP COLUMN IF EXISTS gig_id,
            DROP COLUMN IF EXISTS prepared_before_rider_quit,
            DROP COLUMN IF EXISTS refund_status,
            DROP COLUMN IF EXISTS refund_reference,
            DROP COLUMN IF EXISTS refunded_at,
            DROP COLUMN IF EXISTS payout_status,
            DROP COLUMN IF EXISTS payout_reference,
            DROP COLUMN IF EXISTS paid_out_at,
            DROP COLUMN IF EXISTS paid_out_by;
        -- Payment proof is submitted later now, after a rider accepts.
        ALTER TABLE public.merchant_orders ALTER COLUMN reference_number DROP NOT NULL;
        ALTER TABLE public.merchant_orders ALTER COLUMN status SET DEFAULT 'PENDING_MERCHANT';
    END IF;

    IF to_regclass('public.merchants') IS NOT NULL THEN
        ALTER TABLE public.merchants
            DROP COLUMN IF EXISTS gcash_account_name,
            DROP COLUMN IF EXISTS gcash_mobile_number,
            DROP COLUMN IF EXISTS gcash_qr_url;
    END IF;
END $$;
