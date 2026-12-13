-- COMPLETION_DEDUCTION_GIGSTER_BOOKING (36 chars) did not fit varchar(30).
ALTER TABLE gig_coin_transactions ALTER COLUMN type TYPE VARCHAR(40);
