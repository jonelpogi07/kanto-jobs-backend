-- Percent commission for service providers and properties; flat gigster booking fee in settings.
-- Idempotent: ddl-auto=update also runs.
DO $$
BEGIN
    IF to_regclass('public.service_providers') IS NOT NULL THEN
        ALTER TABLE public.service_providers ADD COLUMN IF NOT EXISTS completion_fee_percent INTEGER;
    END IF;
    IF to_regclass('public.properties') IS NOT NULL THEN
        ALTER TABLE public.properties ADD COLUMN IF NOT EXISTS completion_fee_percent INTEGER;
    END IF;
    IF to_regclass('public.system_settings') IS NOT NULL THEN
        ALTER TABLE public.system_settings ADD COLUMN IF NOT EXISTS gigster_booking_fee INTEGER NOT NULL DEFAULT 25;
    END IF;

    -- Ledger type check: all current TransactionType values + COMPLETION_DEDUCTION_GIGSTER_BOOKING.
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
                'COMPLETION_DEDUCTION_GIGSTER_BOOKING',
                'ADMIN_ADJUSTMENT',
                'REPORT_REFUND',
                'SCREENING_FEE',
                'GCASH_TOPUP'
            ));
    END IF;
END $$;
