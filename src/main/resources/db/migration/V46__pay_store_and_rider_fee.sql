-- Merchant orders: the client pays the store, store open hours, and the store pays the rider at pickup.
-- Idempotent: safe to run twice.

-- The store's GCash, shown to a client only on that order's payment screen.
ALTER TABLE public.merchants ADD COLUMN IF NOT EXISTS gcash_account_name VARCHAR(100);
ALTER TABLE public.merchants ADD COLUMN IF NOT EXISTS gcash_mobile_number VARCHAR(20);
ALTER TABLE public.merchants ADD COLUMN IF NOT EXISTS gcash_qr_url VARCHAR(1000);

-- One opening window per day, Manila time. Existing stores keep the default 8:00 AM - 9:00 PM.
ALTER TABLE public.merchants ADD COLUMN IF NOT EXISTS open_time TIME NOT NULL DEFAULT '08:00:00';
ALTER TABLE public.merchants ADD COLUMN IF NOT EXISTS close_time TIME NOT NULL DEFAULT '21:00:00';

-- The delivery fee the store hands to the rider in cash at pickup.
ALTER TABLE public.merchant_orders ADD COLUMN IF NOT EXISTS rider_fee_paid_at TIMESTAMP;
ALTER TABLE public.merchant_orders ADD COLUMN IF NOT EXISTS rider_fee_reported_at TIMESTAMP;
ALTER TABLE public.merchant_orders ADD COLUMN IF NOT EXISTS rider_fee_unpaid_flagged_at TIMESTAMP;
