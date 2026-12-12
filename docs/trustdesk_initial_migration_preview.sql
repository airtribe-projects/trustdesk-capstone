BEGIN;

CREATE TABLE alembic_version (
    version_num VARCHAR(32) NOT NULL, 
    CONSTRAINT alembic_version_pkc PRIMARY KEY (version_num)
);

-- Running upgrade  -> 091f8f50e807

CREATE TABLE customers (
    customer_id VARCHAR(64) NOT NULL, 
    name VARCHAR(200) NOT NULL, 
    email VARCHAR(320) NOT NULL, 
    tier VARCHAR(50) NOT NULL, 
    country VARCHAR(10) NOT NULL, 
    created_at DATE NOT NULL, 
    verified BOOLEAN NOT NULL, 
    tags JSONB NOT NULL, 
    PRIMARY KEY (customer_id)
);

CREATE INDEX ix_customers_email ON customers (email);

CREATE TABLE eval_runs (
    eval_run_id VARCHAR(64) NOT NULL, 
    started_at TIMESTAMP WITH TIME ZONE NOT NULL, 
    completed_at TIMESTAMP WITH TIME ZONE, 
    total_cases INTEGER NOT NULL, 
    metrics JSONB NOT NULL, 
    case_results JSONB NOT NULL, 
    PRIMARY KEY (eval_run_id)
);

CREATE TABLE knowledge_documents (
    doc_id VARCHAR(100) NOT NULL, 
    title VARCHAR(500) NOT NULL, 
    content TEXT NOT NULL, 
    source_path VARCHAR(500) NOT NULL, 
    version VARCHAR(100) NOT NULL, 
    audience VARCHAR(100) NOT NULL, 
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT now() NOT NULL, 
    checksum VARCHAR(128), 
    chunks JSONB NOT NULL, 
    PRIMARY KEY (doc_id)
);

CREATE TABLE tool_catalog (
    tool_name VARCHAR(100) NOT NULL, 
    description TEXT NOT NULL, 
    risk_level VARCHAR(30) NOT NULL, 
    requires_human_approval BOOLEAN NOT NULL, 
    allowed_categories JSONB NOT NULL, 
    required_fields JSONB NOT NULL, 
    max_amount_inr NUMERIC(12, 2), 
    PRIMARY KEY (tool_name)
);

CREATE TABLE orders (
    order_id VARCHAR(64) NOT NULL, 
    customer_id VARCHAR(64) NOT NULL, 
    status VARCHAR(50) NOT NULL, 
    placed_at DATE NOT NULL, 
    delivered_at DATE, 
    eligible_return_until DATE, 
    total BIGINT NOT NULL, 
    currency VARCHAR(10) NOT NULL, 
    payment_status VARCHAR(50) NOT NULL, 
    tracking_number VARCHAR(150), 
    items JSONB NOT NULL, 
    PRIMARY KEY (order_id), 
    FOREIGN KEY(customer_id) REFERENCES customers (customer_id)
);

CREATE INDEX ix_orders_customer_id ON orders (customer_id);

CREATE TABLE tickets (
    ticket_id VARCHAR(64) NOT NULL, 
    customer_id VARCHAR(64), 
    order_id VARCHAR(64), 
    channel VARCHAR(50) NOT NULL, 
    subject VARCHAR(500) NOT NULL, 
    body TEXT NOT NULL, 
    created_at TIMESTAMP WITH TIME ZONE NOT NULL, 
    status VARCHAR(50) NOT NULL, 
    expected_labels JSONB NOT NULL, 
    PRIMARY KEY (ticket_id), 
    FOREIGN KEY(customer_id) REFERENCES customers (customer_id), 
    FOREIGN KEY(order_id) REFERENCES orders (order_id)
);

CREATE INDEX ix_tickets_customer_id ON tickets (customer_id);

CREATE INDEX ix_tickets_order_id ON tickets (order_id);

CREATE TABLE agent_run_traces (
    run_id VARCHAR(64) NOT NULL, 
    ticket_id VARCHAR(64), 
    run_type VARCHAR(50) NOT NULL, 
    status VARCHAR(50) NOT NULL, 
    retrieved_doc_ids JSONB NOT NULL, 
    tool_calls JSONB NOT NULL, 
    guardrail_results JSONB NOT NULL, 
    model_provider VARCHAR(100), 
    model_name VARCHAR(150), 
    prompt_version VARCHAR(100), 
    latency_ms INTEGER, 
    token_usage JSONB, 
    cost_estimate NUMERIC(12, 6), 
    created_at TIMESTAMP WITH TIME ZONE DEFAULT now() NOT NULL, 
    PRIMARY KEY (run_id), 
    FOREIGN KEY(ticket_id) REFERENCES tickets (ticket_id)
);

CREATE INDEX ix_agent_run_traces_ticket_id ON agent_run_traces (ticket_id);

CREATE TABLE draft_replies (
    draft_id VARCHAR(64) NOT NULL, 
    ticket_id VARCHAR(64) NOT NULL, 
    status VARCHAR(50) NOT NULL, 
    body TEXT NOT NULL, 
    citations JSONB NOT NULL, 
    created_at TIMESTAMP WITH TIME ZONE DEFAULT now() NOT NULL, 
    PRIMARY KEY (draft_id), 
    FOREIGN KEY(ticket_id) REFERENCES tickets (ticket_id)
);

CREATE INDEX ix_draft_replies_ticket_id ON draft_replies (ticket_id);

CREATE TABLE tool_action_requests (
    action_id VARCHAR(64) NOT NULL, 
    ticket_id VARCHAR(64) NOT NULL, 
    tool_name VARCHAR(100) NOT NULL, 
    payload JSONB NOT NULL, 
    risk_level VARCHAR(30) NOT NULL, 
    requires_human_approval BOOLEAN NOT NULL, 
    status VARCHAR(50) NOT NULL, 
    idempotency_key VARCHAR(255) NOT NULL, 
    created_at TIMESTAMP WITH TIME ZONE DEFAULT now() NOT NULL, 
    executed_at TIMESTAMP WITH TIME ZONE, 
    PRIMARY KEY (action_id), 
    FOREIGN KEY(ticket_id) REFERENCES tickets (ticket_id), 
    FOREIGN KEY(tool_name) REFERENCES tool_catalog (tool_name), 
    UNIQUE (idempotency_key)
);

CREATE INDEX ix_tool_action_requests_ticket_id ON tool_action_requests (ticket_id);

CREATE TABLE approvals (
    approval_id VARCHAR(64) NOT NULL, 
    action_id VARCHAR(64), 
    draft_id VARCHAR(64), 
    reviewer_id VARCHAR(100) NOT NULL, 
    decision VARCHAR(50) NOT NULL, 
    reason TEXT, 
    created_at TIMESTAMP WITH TIME ZONE DEFAULT now() NOT NULL, 
    PRIMARY KEY (approval_id), 
    CONSTRAINT ck_approval_single_target CHECK (
            (action_id IS NOT NULL AND draft_id IS NULL)
            OR
            (action_id IS NULL AND draft_id IS NOT NULL)
            ), 
    FOREIGN KEY(action_id) REFERENCES tool_action_requests (action_id), 
    FOREIGN KEY(draft_id) REFERENCES draft_replies (draft_id)
);

INSERT INTO alembic_version (version_num) VALUES ('091f8f50e807') RETURNING alembic_version.version_num;

COMMIT;

