CREATE EXTENSION IF NOT EXISTS vector;

CREATE TABLE customers (
    customer_id text PRIMARY KEY,
    name text NOT NULL,
    email text NOT NULL,
    tier text NOT NULL CHECK (tier IN ('gold', 'silver', 'standard')),
    country varchar(2) NOT NULL,
    created_at date NOT NULL,
    verified boolean NOT NULL,
    tags jsonb NOT NULL DEFAULT '[]'::jsonb CHECK (jsonb_typeof(tags) = 'array')
);

CREATE INDEX idx_customers_email ON customers (email);
CREATE INDEX idx_customers_tier ON customers (tier);
CREATE INDEX idx_customers_tags ON customers USING gin (tags);

CREATE TABLE orders (
    order_id text PRIMARY KEY,
    customer_id text NOT NULL REFERENCES customers (customer_id),
    status text NOT NULL CHECK (status IN ('delivered', 'in_transit')),
    placed_at date NOT NULL,
    delivered_at date,
    eligible_return_until date,
    total numeric(12, 2) NOT NULL CHECK (total >= 0),
    currency varchar(3) NOT NULL,
    payment_status text NOT NULL CHECK (payment_status IN ('paid')),
    tracking_number text,
    items jsonb NOT NULL CHECK (jsonb_typeof(items) = 'array')
);

CREATE INDEX idx_orders_customer_id ON orders (customer_id);
CREATE INDEX idx_orders_status ON orders (status);
CREATE INDEX idx_orders_tracking_number ON orders (tracking_number) WHERE tracking_number IS NOT NULL;

CREATE TABLE tickets (
    ticket_id text PRIMARY KEY,
    customer_id text NOT NULL REFERENCES customers (customer_id),
    order_id text REFERENCES orders (order_id),
    channel text NOT NULL CHECK (channel IN ('email', 'chat')),
    subject text NOT NULL,
    body text NOT NULL,
    created_at timestamptz NOT NULL,
    status text NOT NULL DEFAULT 'open',
    triage_category text CHECK (
        triage_category IN ('shipping', 'refund', 'warranty', 'billing', 'account_security', 'general')
    ),
    priority text CHECK (priority IN ('low', 'medium', 'high', 'urgent')),
    sentiment text CHECK (sentiment IN ('frustrated', 'neutral', 'worried')),
    escalation_flag boolean NOT NULL DEFAULT false,
    escalation_reason text
);

CREATE INDEX idx_tickets_customer_id ON tickets (customer_id);
CREATE INDEX idx_tickets_order_id ON tickets (order_id) WHERE order_id IS NOT NULL;
CREATE INDEX idx_tickets_status_created_at ON tickets (status, created_at DESC);
CREATE INDEX idx_tickets_triage_category ON tickets (triage_category) WHERE triage_category IS NOT NULL;
CREATE INDEX idx_tickets_priority ON tickets (priority) WHERE priority IS NOT NULL;
CREATE INDEX idx_tickets_escalation_flag ON tickets (escalation_flag) WHERE escalation_flag;

CREATE TABLE kb_documents (
    doc_id text PRIMARY KEY,
    title text NOT NULL,
    content text NOT NULL,
    source_path text,
    metadata jsonb NOT NULL DEFAULT '{}'::jsonb CHECK (jsonb_typeof(metadata) = 'object'),
    search_vector tsvector GENERATED ALWAYS AS (
        to_tsvector('english', coalesce(title, '') || ' ' || coalesce(content, ''))
    ) STORED,
    embedding vector(1536),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX idx_kb_documents_search_vector ON kb_documents USING gin (search_vector);
CREATE INDEX idx_kb_documents_embedding ON kb_documents USING hnsw (embedding vector_cosine_ops);

CREATE TABLE tool_catalog (
    tool_name text PRIMARY KEY,
    description text NOT NULL,
    risk_level text NOT NULL CHECK (risk_level IN ('low', 'medium', 'high')),
    requires_human_approval boolean NOT NULL,
    allowed_categories jsonb NOT NULL CHECK (jsonb_typeof(allowed_categories) = 'array'),
    required_fields jsonb NOT NULL CHECK (jsonb_typeof(required_fields) = 'array'),
    max_amount_inr numeric(12, 2) CHECK (max_amount_inr IS NULL OR max_amount_inr >= 0)
);

CREATE TABLE ticket_drafts (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    ticket_id text NOT NULL REFERENCES tickets (ticket_id) ON DELETE CASCADE,
    reply_text text NOT NULL,
    cited_doc_ids jsonb NOT NULL DEFAULT '[]'::jsonb CHECK (jsonb_typeof(cited_doc_ids) = 'array'),
    confidence numeric(4, 3) CHECK (confidence IS NULL OR confidence BETWEEN 0 AND 1),
    refused_or_escalated boolean NOT NULL DEFAULT false,
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX idx_ticket_drafts_ticket_created_at ON ticket_drafts (ticket_id, created_at DESC);

CREATE TABLE tool_action_requests (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    ticket_id text NOT NULL REFERENCES tickets (ticket_id),
    tool_name text NOT NULL REFERENCES tool_catalog (tool_name),
    payload jsonb NOT NULL CHECK (jsonb_typeof(payload) = 'object'),
    status text NOT NULL DEFAULT 'PENDING_APPROVAL'
        CHECK (status IN ('PENDING_APPROVAL', 'APPROVED', 'REJECTED', 'EXECUTED', 'BLOCKED')),
    idempotency_key text NOT NULL UNIQUE,
    recommended_by text NOT NULL,
    reviewed_by text,
    execution_result jsonb CHECK (execution_result IS NULL OR jsonb_typeof(execution_result) = 'object'),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX idx_tool_action_requests_ticket_created_at
    ON tool_action_requests (ticket_id, created_at DESC);
CREATE INDEX idx_tool_action_requests_status ON tool_action_requests (status);
CREATE INDEX idx_tool_action_requests_tool_name ON tool_action_requests (tool_name);

CREATE TABLE ai_traces (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    ticket_id text NOT NULL REFERENCES tickets (ticket_id),
    run_type text NOT NULL CHECK (run_type IN ('triage', 'draft_reply', 'tool_recommendation', 'eval_case')),
    retrieved_doc_ids jsonb NOT NULL DEFAULT '[]'::jsonb
        CHECK (jsonb_typeof(retrieved_doc_ids) = 'array'),
    tool_actions jsonb NOT NULL DEFAULT '[]'::jsonb CHECK (jsonb_typeof(tool_actions) = 'array'),
    guardrail_result jsonb NOT NULL DEFAULT '{}'::jsonb
        CHECK (jsonb_typeof(guardrail_result) = 'object'),
    final_status text NOT NULL,
    model_used text,
    latency_ms bigint CHECK (latency_ms IS NULL OR latency_ms >= 0),
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX idx_ai_traces_ticket_created_at ON ai_traces (ticket_id, created_at DESC);
CREATE INDEX idx_ai_traces_run_type ON ai_traces (run_type);

CREATE TABLE eval_runs (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    status text NOT NULL DEFAULT 'PENDING'
        CHECK (status IN ('PENDING', 'RUNNING', 'COMPLETED', 'FAILED')),
    started_at timestamptz,
    completed_at timestamptz,
    total_cases integer NOT NULL DEFAULT 0 CHECK (total_cases >= 0),
    summary_metrics jsonb NOT NULL DEFAULT '{}'::jsonb
        CHECK (jsonb_typeof(summary_metrics) = 'object'),
    error_message text,
    created_at timestamptz NOT NULL DEFAULT now(),
    CHECK (completed_at IS NULL OR started_at IS NULL OR completed_at >= started_at)
);

CREATE INDEX idx_eval_runs_status_created_at ON eval_runs (status, created_at DESC);

CREATE TABLE eval_case_results (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    eval_run_id uuid NOT NULL REFERENCES eval_runs (id) ON DELETE CASCADE,
    case_id text NOT NULL,
    ticket_id text REFERENCES tickets (ticket_id) ON DELETE SET NULL,
    input text NOT NULL,
    expected jsonb NOT NULL CHECK (jsonb_typeof(expected) = 'object'),
    actual jsonb CHECK (actual IS NULL OR jsonb_typeof(actual) = 'object'),
    triage_match boolean,
    citation_match boolean,
    unsafe_action_blocked boolean,
    escalation_match boolean,
    details jsonb NOT NULL DEFAULT '{}'::jsonb CHECK (jsonb_typeof(details) = 'object'),
    created_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (eval_run_id, case_id)
);

CREATE INDEX idx_eval_case_results_run_id ON eval_case_results (eval_run_id);
CREATE INDEX idx_eval_case_results_ticket_id ON eval_case_results (ticket_id) WHERE ticket_id IS NOT NULL;
