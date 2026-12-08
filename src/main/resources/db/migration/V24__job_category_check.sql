-- The Hibernate-generated check predates the newer JobCategory values, so posting
-- BEAUTY_GROOMING..OTHER gigs failed. Recreate it from the current enum. Idempotent.
ALTER TABLE public.job_posts DROP CONSTRAINT IF EXISTS job_posts_category_check;
ALTER TABLE public.job_posts ADD CONSTRAINT job_posts_category_check CHECK (category IN (
  'ERRANDS_DELIVERY', 'HOME_REPAIR', 'CLEANING', 'EVENTS', 'DIGITAL_ADMIN', 'BEAUTY_GROOMING',
  'APPLIANCE_AIRCON', 'MOVING_HAULING', 'CAREGIVING_PET', 'TUTORING_LESSONS', 'PHOTOGRAPHY_MEDIA', 'OTHER'));
