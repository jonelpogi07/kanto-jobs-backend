-- Terms and Privacy acceptance. Existing users keep NULL and are asked to accept again on next sign-in.
ALTER TABLE public.users ADD COLUMN IF NOT EXISTS accepted_terms_version VARCHAR(32);
ALTER TABLE public.users ADD COLUMN IF NOT EXISTS accepted_terms_at TIMESTAMP;
