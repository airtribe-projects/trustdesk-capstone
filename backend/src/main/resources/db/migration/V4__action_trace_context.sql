ALTER TABLE tool_action_requests
    ADD COLUMN trace_retrieved_doc_ids jsonb NOT NULL DEFAULT '[]'::jsonb
        CHECK (jsonb_typeof(trace_retrieved_doc_ids) = 'array'),
    ADD COLUMN trace_guardrail_result jsonb NOT NULL DEFAULT '{}'::jsonb
        CHECK (jsonb_typeof(trace_guardrail_result) = 'object');
