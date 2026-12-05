DO $$
BEGIN
    -- GCash top-up configuration on system settings.
    IF to_regclass('public.system_settings') IS NOT NULL THEN
        ALTER TABLE public.system_settings ADD COLUMN IF NOT EXISTS gcash_qr_url TEXT;
        ALTER TABLE public.system_settings ADD COLUMN IF NOT EXISTS gcash_account_name VARCHAR(200);
        ALTER TABLE public.system_settings ADD COLUMN IF NOT EXISTS gcash_mobile_number VARCHAR(30);
    END IF;

    -- Allow GCash top-up credits in the GigCoin ledger.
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
                'SCREENING_FEE',
                'GCASH_TOPUP'
            ));
    END IF;

    -- Manual GCash GigCoin top-up requests awaiting admin review.
    IF to_regclass('public.users') IS NOT NULL THEN
        CREATE TABLE IF NOT EXISTS public.gigcoin_topup_requests (
            id BIGSERIAL PRIMARY KEY,
            user_id BIGINT NOT NULL REFERENCES public.users(id) ON DELETE CASCADE,
            gigcoins_amount INTEGER NOT NULL,
            amount_php INTEGER NOT NULL,
            payment_method VARCHAR(20) NOT NULL DEFAULT 'GCASH',
            reference_number VARCHAR(100) NOT NULL,
            proof_url TEXT,
            status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
            admin_note TEXT,
            reviewed_by_user_id BIGINT REFERENCES public.users(id) ON DELETE SET NULL,
            created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
            reviewed_at TIMESTAMP,
            CONSTRAINT gigcoin_topup_requests_gigcoins_positive CHECK (gigcoins_amount > 0),
            CONSTRAINT gigcoin_topup_requests_php_positive CHECK (amount_php > 0),
            CONSTRAINT gigcoin_topup_requests_status_check CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED'))
        );

        CREATE INDEX IF NOT EXISTS idx_topup_requests_user ON public.gigcoin_topup_requests(user_id, created_at DESC);
        CREATE INDEX IF NOT EXISTS idx_topup_requests_status ON public.gigcoin_topup_requests(status);
        CREATE INDEX IF NOT EXISTS idx_topup_requests_reference ON public.gigcoin_topup_requests(reference_number);
    END IF;
END
$$;
