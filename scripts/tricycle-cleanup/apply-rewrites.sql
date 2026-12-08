-- Tricycle cleanup (spec 2026-12-09-tricycle-design.md §7.4), step 2: owner-approved rewrites (2026-12-09).
-- Moves old errands/delivery gigs to OTHER with non-errand text, then cancels the ones still open.
BEGIN;
UPDATE job_posts SET category = 'OTHER', title = 'Tulong sa pag-aayos ng listahan ng bilihin',
  description = 'Tulungan akong ayusin at i-budget ang lingguhang listahan ng bilihin sa bahay.' WHERE id = 10;
UPDATE job_posts SET category = 'OTHER', title = 'Tulong sa pag-aayos ng mga dokumento',
  description = 'Tulungan akong ayusin at i-file ang mga papeles sa bahay bago mag-4PM.' WHERE id = 13;
UPDATE job_posts SET category = 'OTHER', title = 'Pag-aayos ng pantry at stock ng bahay',
  description = 'Ayusin ang pantry at gumawa ng listahan ng kulang na stock sa bahay.' WHERE id = 17;
UPDATE job_posts SET category = 'OTHER', title = 'Tulong sa paghahanda ng birthday party',
  description = 'Tulungan akong mag-ayos ng mesa at dekorasyon para sa birthday sa Culubasa.' WHERE id = 20;
UPDATE job_posts SET category = 'OTHER', title = 'Pag-aayos ng gamot at iskedyul ni lola',
  description = 'Ayusin ang lalagyan ng gamot ni lola at gumawa ng iskedyul ng pag-inom.' WHERE id = 23;
UPDATE job_posts SET status = 'CANCELLED' WHERE id IN (10, 13, 17, 20, 23) AND status IN ('OPEN', 'IN_PROGRESS');
COMMIT;
