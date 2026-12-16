ALTER TABLE eval_runs
    ADD COLUMN IF NOT EXISTS prompt_version varchar(100) NOT NULL DEFAULT 'v1.0',
    ADD COLUMN IF NOT EXISTS chat_model varchar(255),
    ADD COLUMN IF NOT EXISTS provider_name varchar(64),
    ADD COLUMN IF NOT EXISTS run_label varchar(100),
    ADD COLUMN IF NOT EXISTS avg_latency_ms bigint,
    ADD COLUMN IF NOT EXISTS total_duration_ms bigint;
