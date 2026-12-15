ALTER TABLE ai_traces DROP CONSTRAINT IF EXISTS ai_traces_run_type_check;

ALTER TABLE ai_traces
    ADD CONSTRAINT ai_traces_run_type_check
        CHECK (run_type IN ('triage', 'draft_reply', 'tool_recommendation', 'eval_case', 'TRIAGE', 'DRAFT'));

CREATE TABLE ai_jobs (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    ticket_id text NOT NULL REFERENCES tickets (ticket_id),
    status text NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'RUNNING', 'COMPLETED', 'FAILED')),
    result jsonb CHECK (result IS NULL OR jsonb_typeof(result) = 'object'),
    error_message text,
    created_at timestamptz NOT NULL DEFAULT now(),
    started_at timestamptz,
    completed_at timestamptz,
    CHECK (completed_at IS NULL OR started_at IS NULL OR completed_at >= started_at)
);

CREATE INDEX idx_ai_jobs_status_created_at ON ai_jobs (status, created_at DESC);
CREATE INDEX idx_ai_jobs_ticket_created_at ON ai_jobs (ticket_id, created_at DESC);
