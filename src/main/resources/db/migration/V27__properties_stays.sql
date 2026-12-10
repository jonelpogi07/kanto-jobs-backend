-- Properties / stays feature. Idempotent: ddl-auto=update also runs.
DO $$
DECLARE c RECORD;
BEGIN
    IF to_regclass('public.system_settings') IS NOT NULL THEN
        ALTER TABLE public.system_settings ADD COLUMN IF NOT EXISTS properties_enabled BOOLEAN NOT NULL DEFAULT TRUE;
    END IF;

    -- Ledger type check: all current TransactionType values + COMPLETION_DEDUCTION_STAY.
    IF to_regclass('public.gig_coin_transactions') IS NOT NULL THEN
        ALTER TABLE public.gig_coin_transactions DROP CONSTRAINT IF EXISTS gig_coin_transactions_type_check;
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
                'COMPLETION_DEDUCTION_STAY',
                'ADMIN_ADJUSTMENT',
                'REPORT_REFUND',
                'SCREENING_FEE',
                'GCASH_TOPUP'
            ));
    END IF;

    -- reviews.work_type is VARCHAR(20); drop any Hibernate-generated enum check so STAY is accepted.
    IF to_regclass('public.reviews') IS NOT NULL THEN
        FOR c IN
            SELECT conname FROM pg_constraint
            WHERE conrelid = 'public.reviews'::regclass AND contype = 'c'
              AND pg_get_constraintdef(oid) ILIKE '%work_type%'
        LOOP
            EXECUTE format('ALTER TABLE public.reviews DROP CONSTRAINT %I', c.conname);
        END LOOP;
    END IF;

    IF to_regclass('public.users') IS NOT NULL THEN
        CREATE TABLE IF NOT EXISTS public.properties (
            id BIGSERIAL PRIMARY KEY,
            owner_id BIGINT NOT NULL REFERENCES public.users(id) ON DELETE CASCADE,
            name VARCHAR(120) NOT NULL,
            type VARCHAR(20) NOT NULL,
            description VARCHAR(2000),
            thumbnail_image VARCHAR(1000),
            barangay VARCHAR(120) NOT NULL,
            city VARCHAR(120) NOT NULL,
            lat DOUBLE PRECISION,
            lng DOUBLE PRECISION,
            check_in_time TIME,
            check_out_time TIME,
            is_verified BOOLEAN NOT NULL DEFAULT FALSE,
            is_active BOOLEAN NOT NULL DEFAULT TRUE,
            rating_average DOUBLE PRECISION DEFAULT 0,
            rating_count INTEGER DEFAULT 0,
            completion_gig_coins_deduction INTEGER NOT NULL DEFAULT 0,
            owner_cancellation_count INTEGER NOT NULL DEFAULT 0,
            created_at TIMESTAMP,
            updated_at TIMESTAMP
        );
        CREATE INDEX IF NOT EXISTS idx_property_owner ON public.properties (owner_id);
        CREATE INDEX IF NOT EXISTS idx_property_review_status ON public.properties (is_verified, is_active);

        CREATE TABLE IF NOT EXISTS public.property_photos (
            property_id BIGINT NOT NULL REFERENCES public.properties(id) ON DELETE CASCADE,
            photo_url VARCHAR(1000)
        );

        CREATE TABLE IF NOT EXISTS public.room_types (
            id BIGSERIAL PRIMARY KEY,
            property_id BIGINT NOT NULL REFERENCES public.properties(id) ON DELETE CASCADE,
            name VARCHAR(120) NOT NULL,
            description VARCHAR(2000),
            price_per_night DOUBLE PRECISION NOT NULL,
            max_guests INTEGER NOT NULL,
            unit_count INTEGER NOT NULL,
            is_active BOOLEAN NOT NULL DEFAULT TRUE
        );
        CREATE INDEX IF NOT EXISTS idx_room_type_property ON public.room_types (property_id);

        CREATE TABLE IF NOT EXISTS public.room_type_photos (
            room_type_id BIGINT NOT NULL REFERENCES public.room_types(id) ON DELETE CASCADE,
            photo_url VARCHAR(1000)
        );

        CREATE TABLE IF NOT EXISTS public.stay_bookings (
            id BIGSERIAL PRIMARY KEY,
            guest_id BIGINT NOT NULL REFERENCES public.users(id) ON DELETE CASCADE,
            property_id BIGINT NOT NULL REFERENCES public.properties(id) ON DELETE CASCADE,
            room_type_id BIGINT NOT NULL REFERENCES public.room_types(id) ON DELETE CASCADE,
            quantity INTEGER NOT NULL,
            check_in DATE NOT NULL,
            check_out DATE NOT NULL,
            guests INTEGER NOT NULL,
            payment_method VARCHAR(20) NOT NULL,
            total_price DOUBLE PRECISION NOT NULL,
            status VARCHAR(20) NOT NULL,
            cancel_reason VARCHAR(500),
            cancelled_by_id BIGINT REFERENCES public.users(id) ON DELETE SET NULL,
            cancelled_at TIMESTAMP,
            completed_at TIMESTAMP,
            created_at TIMESTAMP,
            updated_at TIMESTAMP
        );
        CREATE INDEX IF NOT EXISTS idx_stay_room_status_dates ON public.stay_bookings (room_type_id, status, check_in, check_out);
        CREATE INDEX IF NOT EXISTS idx_stay_guest ON public.stay_bookings (guest_id);

        CREATE TABLE IF NOT EXISTS public.room_blocks (
            id BIGSERIAL PRIMARY KEY,
            room_type_id BIGINT NOT NULL REFERENCES public.room_types(id) ON DELETE CASCADE,
            start_date DATE NOT NULL,
            end_date DATE NOT NULL,
            units INTEGER NOT NULL,
            note VARCHAR(500)
        );
        CREATE INDEX IF NOT EXISTS idx_room_block_room_dates ON public.room_blocks (room_type_id, start_date, end_date);
    END IF;
END
$$;
