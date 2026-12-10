-- "Nearby" becomes a map distance. Old rows keep a null pin and fall back to the barangay text match.
ALTER TABLE public.job_posts
  ADD COLUMN IF NOT EXISTS location_lat DOUBLE PRECISION,
  ADD COLUMN IF NOT EXISTS location_lng DOUBLE PRECISION;

CREATE INDEX IF NOT EXISTS idx_user_home_pin ON public.users (home_lat, home_lng) WHERE home_lat IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_job_location ON public.job_posts (location_lat, location_lng) WHERE location_lat IS NOT NULL;
