ALTER TABLE public.applications
    ADD COLUMN IF NOT EXISTS agreed_from_amount DOUBLE PRECISION;
