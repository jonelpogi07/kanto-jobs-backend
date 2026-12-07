-- Update reviews table to support unified rating across STANDARD, INVITE, and DIRECT_BOOKING work types.
-- Adds work_type + work_id columns and unique index on (reviewer_id, work_type, work_id).
DO $$
BEGIN
    IF to_regclass('public.reviews') IS NOT NULL THEN
        -- Add work_type column (nullable initially for backfill)
        IF NOT EXISTS (
            SELECT 1 FROM information_schema.columns
            WHERE table_name = 'reviews' AND column_name = 'work_type'
        ) THEN
            ALTER TABLE public.reviews ADD COLUMN work_type VARCHAR(20);
        END IF;

        -- Add work_id column (nullable initially for backfill)
        IF NOT EXISTS (
            SELECT 1 FROM information_schema.columns
            WHERE table_name = 'reviews' AND column_name = 'work_id'
        ) THEN
            ALTER TABLE public.reviews ADD COLUMN work_id BIGINT;
        END IF;

        -- Backfill existing reviews: work_type = STANDARD, work_id = job_id
        UPDATE public.reviews
        SET work_type = 'STANDARD', work_id = job_id
        WHERE work_type IS NULL;

        -- Make columns non-nullable after backfill
        ALTER TABLE public.reviews ALTER COLUMN work_type SET NOT NULL;
        ALTER TABLE public.reviews ALTER COLUMN work_id SET NOT NULL;

        -- Create unique index on (reviewer_id, work_type, work_id) to enforce one review per rater per work item
        IF NOT EXISTS (
            SELECT 1 FROM pg_indexes
            WHERE tablename = 'reviews' AND indexname = 'ux_review_rater_work'
        ) THEN
            CREATE UNIQUE INDEX IF NOT EXISTS ux_review_rater_work
                ON public.reviews (reviewer_id, work_type, work_id);
        END IF;

        -- Drop old unique index on (job_id, reviewer_id) since it's now superseded
        IF EXISTS (
            SELECT 1 FROM pg_indexes
            WHERE tablename = 'reviews' AND indexname = 'ux_review_job_reviewer'
        ) THEN
            DROP INDEX IF EXISTS public.ux_review_job_reviewer;
        END IF;
    END IF;
END
$$;
