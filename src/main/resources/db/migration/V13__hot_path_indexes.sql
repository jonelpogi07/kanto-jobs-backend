CREATE INDEX IF NOT EXISTS idx_report_status_deadline
    ON public.reports (status, appeal_deadline);

CREATE INDEX IF NOT EXISTS idx_app_job_status
    ON public.applications (job_id, status);

CREATE INDEX IF NOT EXISTS idx_cm_thread_id
    ON public.chat_messages (thread_id, id);

CREATE INDEX IF NOT EXISTS idx_topup_status_created
    ON public.gigcoin_topup_requests (status, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_job_status_created
    ON public.job_posts (status, created_at DESC);
