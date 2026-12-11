DO $$
BEGIN
    IF to_regclass('public.merchants') IS NOT NULL THEN
        ALTER TABLE public.merchants ADD COLUMN IF NOT EXISTS gcash_account_name VARCHAR(200);
        ALTER TABLE public.merchants ADD COLUMN IF NOT EXISTS gcash_mobile_number VARCHAR(30);
        ALTER TABLE public.merchants ADD COLUMN IF NOT EXISTS gcash_qr_url TEXT;
        ALTER TABLE public.merchants ADD COLUMN IF NOT EXISTS completion_fee_percent INTEGER NOT NULL DEFAULT 10;
    END IF;

    IF to_regclass('public.job_posts') IS NOT NULL THEN
        ALTER TABLE public.job_posts ADD COLUMN IF NOT EXISTS merchant_order_id BIGINT;
    END IF;

    IF to_regclass('public.merchants') IS NOT NULL AND to_regclass('public.users') IS NOT NULL THEN
        CREATE TABLE IF NOT EXISTS public.merchant_orders (
            id BIGSERIAL PRIMARY KEY,
            merchant_id BIGINT NOT NULL REFERENCES public.merchants(id) ON DELETE CASCADE,
            client_id BIGINT NOT NULL REFERENCES public.users(id) ON DELETE CASCADE,
            item_subtotal DOUBLE PRECISION,
            fee_percent INTEGER,
            fee_gig_coins INTEGER,
            barangay VARCHAR(255),
            city VARCHAR(255),
            landmark VARCHAR(255),
            dropoff_lat DOUBLE PRECISION,
            dropoff_lng DOUBLE PRECISION,
            dropoff_label VARCHAR(255),
            timing VARCHAR(30),
            scheduled_at TIMESTAMP,
            estimated_duration VARCHAR(255),
            rider_fee DOUBLE PRECISION,
            is_negotiable BOOLEAN,
            reference_number VARCHAR(100) NOT NULL,
            proof_url VARCHAR(1000),
            client_gcash_number VARCHAR(30),
            status VARCHAR(30) NOT NULL DEFAULT 'PENDING_PAYMENT',
            payment_reviewed_by BIGINT,
            payment_reviewed_at TIMESTAMP,
            admin_note VARCHAR(1000),
            decline_reason VARCHAR(500),
            merchant_deadline TIMESTAMP,
            rider_deadline TIMESTAMP,
            out_for_delivery_at TIMESTAMP,
            gig_id BIGINT,
            prepared_before_rider_quit BOOLEAN DEFAULT FALSE,
            refund_status VARCHAR(20) NOT NULL DEFAULT 'NONE',
            refund_reference VARCHAR(100),
            refunded_at TIMESTAMP,
            payout_status VARCHAR(20) NOT NULL DEFAULT 'NOT_DUE',
            payout_reference VARCHAR(100),
            paid_out_at TIMESTAMP,
            paid_out_by BIGINT,
            created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
            updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
        );
        CREATE TABLE IF NOT EXISTS public.merchant_order_items (
            order_id BIGINT NOT NULL REFERENCES public.merchant_orders(id) ON DELETE CASCADE,
            product_id BIGINT,
            product_name VARCHAR(255),
            quantity INTEGER,
            unit_price DOUBLE PRECISION,
            notes VARCHAR(200)
        );
        CREATE TABLE IF NOT EXISTS public.merchant_order_payment_methods (
            order_id BIGINT NOT NULL REFERENCES public.merchant_orders(id) ON DELETE CASCADE,
            payment_method VARCHAR(30)
        );
        CREATE INDEX IF NOT EXISTS idx_merchant_orders_merchant ON public.merchant_orders (merchant_id, created_at DESC);
        CREATE INDEX IF NOT EXISTS idx_merchant_orders_client ON public.merchant_orders (client_id, created_at DESC);
        CREATE INDEX IF NOT EXISTS idx_merchant_orders_status ON public.merchant_orders (status);
        CREATE INDEX IF NOT EXISTS idx_merchant_orders_reference ON public.merchant_orders (reference_number);
        CREATE INDEX IF NOT EXISTS idx_merchant_orders_gig ON public.merchant_orders (gig_id);
    END IF;
END $$;
