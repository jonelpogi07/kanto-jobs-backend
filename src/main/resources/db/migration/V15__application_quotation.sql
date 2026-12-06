ALTER TABLE public.applications
    ADD COLUMN IF NOT EXISTS quote_amount DOUBLE PRECISION;
