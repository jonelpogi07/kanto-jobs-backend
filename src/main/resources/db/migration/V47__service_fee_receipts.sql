-- Service fee receipts: the client pays the service fee to the partner inside the total;
-- the partner pays the same whole number in GigCoins on completion.
-- Existing rows keep 0 so their totals and receipts do not change.

ALTER TABLE public.merchant_orders ADD COLUMN IF NOT EXISTS service_fee DOUBLE PRECISION NOT NULL DEFAULT 0;

ALTER TABLE public.job_posts ADD COLUMN IF NOT EXISTS platform_fee_percent INTEGER;
ALTER TABLE public.job_posts ADD COLUMN IF NOT EXISTS platform_fee DOUBLE PRECISION NOT NULL DEFAULT 0;

ALTER TABLE public.stay_bookings ADD COLUMN IF NOT EXISTS service_fee_percent INTEGER;
ALTER TABLE public.stay_bookings ADD COLUMN IF NOT EXISTS service_fee DOUBLE PRECISION NOT NULL DEFAULT 0;
