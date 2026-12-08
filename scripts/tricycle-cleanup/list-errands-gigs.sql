-- Tricycle cleanup (spec 2026-12-09-tricycle-design.md §7.4), step 1: read-only listing.
-- Run against the target database, review every row, then generate apply-rewrites.sql
-- from the owner-approved title/description table. Nothing here changes data.
SELECT id, status, source_type, title, description
FROM job_posts
WHERE category = 'ERRANDS_DELIVERY'
  AND tricycle_mode IS NULL
ORDER BY id;
