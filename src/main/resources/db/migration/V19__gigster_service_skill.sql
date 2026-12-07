ALTER TABLE public.gigster_services
    ADD COLUMN IF NOT EXISTS skill VARCHAR(40);
