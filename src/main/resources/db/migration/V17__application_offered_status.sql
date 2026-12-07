-- Accepting an application now stores the OFFERED status, which the original
-- applications_status_check rejected ("Duplicate value" 409 on accept).
DO $$
BEGIN
    IF to_regclass('public.applications') IS NOT NULL THEN
        ALTER TABLE public.applications DROP CONSTRAINT IF EXISTS applications_status_check;
        ALTER TABLE public.applications
            ADD CONSTRAINT applications_status_check
            CHECK (status IN ('INVITED', 'PENDING', 'SCREENING', 'OFFERED', 'ACCEPTED', 'REJECTED', 'CANCELLED'));
    END IF;
END
$$;
