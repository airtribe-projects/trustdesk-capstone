ALTER TABLE tool_action_requests
    ADD COLUMN execution_idempotency_key text UNIQUE,
    ADD COLUMN rejection_reason text;

ALTER TABLE ai_traces DROP CONSTRAINT IF EXISTS ai_traces_run_type_check;

ALTER TABLE ai_traces
    ADD CONSTRAINT ai_traces_run_type_check
        CHECK (run_type IN (
            'triage', 'draft_reply', 'tool_recommendation', 'eval_case',
            'TRIAGE', 'DRAFT', 'TOOL_APPROVAL', 'TOOL_EXECUTION'
        ));
