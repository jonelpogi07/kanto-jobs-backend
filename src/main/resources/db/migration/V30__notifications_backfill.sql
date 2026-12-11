-- Repeats V29's two legacy chat_messages UPDATEs. V29 was applied to the shared database early (via test runs),
-- and the old backend kept writing type='system' rows with offer/counter-offer/... eventKeys and unread read_at
-- until this release was deployed. Flyway never re-runs V29, so this catches those rows. Idempotent: both
-- statements only touch rows still matching their predicates. Predicates copied verbatim from V29.
UPDATE chat_messages SET type = 'marker'
 WHERE type = 'system' AND (data LIKE '%"eventKey":"offer:%' OR data LIKE '%"eventKey":"counter-offer:%'
   OR data LIKE '%"eventKey":"counter-offer-accepted:%' OR data LIKE '%"eventKey":"offer-ended:%'
   OR data LIKE '%"eventKey":"invitation-accepted:%');
UPDATE chat_messages SET read_at = now() WHERE type = 'system' AND read_at IS NULL;
