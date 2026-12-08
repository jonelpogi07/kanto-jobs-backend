-- Back-and-forth price negotiation between poster and applicant.
-- quote_amount keeps holding the price currently on the table.
ALTER TABLE public.applications
    ADD COLUMN IF NOT EXISTS offer_by VARCHAR(16),
    ADD COLUMN IF NOT EXISTS offer_status VARCHAR(24),
    ADD COLUMN IF NOT EXISTS offer_round INTEGER NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS offer_history JSONB;

-- Quotes still waiting on the poster become the opening offer of a negotiation.
UPDATE public.applications
SET offer_by = 'APPLICANT',
    offer_status = 'PENDING_POSTER',
    offer_history = jsonb_build_array(jsonb_build_object(
        'senderRole', 'APPLICANT',
        'amount', quote_amount,
        'note', NULL,
        'createdAt', to_char(COALESCE(created_at, CURRENT_TIMESTAMP), 'YYYY-MM-DD"T"HH24:MI:SS'),
        'status', 'PENDING'))
WHERE quote_amount IS NOT NULL
  AND status IN ('PENDING', 'SCREENING')
  AND offer_status IS NULL;
