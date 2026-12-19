ALTER TABLE tool_action_requests
    ADD COLUMN IF NOT EXISTS review_note text;

CREATE TABLE audit_events (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    ticket_id text NOT NULL REFERENCES tickets (ticket_id),
    action_id uuid REFERENCES tool_action_requests (id),
    event_type varchar(64) NOT NULL,
    actor_email varchar(255) NOT NULL,
    actor_role varchar(32) NOT NULL,
    decision_note text,
    metadata_json jsonb NOT NULL DEFAULT '{}'::jsonb
        CHECK (jsonb_typeof(metadata_json) = 'object'),
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX idx_audit_events_ticket_created_at
    ON audit_events (ticket_id, created_at, id);

CREATE FUNCTION prevent_audit_event_mutation()
RETURNS trigger
LANGUAGE plpgsql
AS $$
BEGIN
    RAISE EXCEPTION 'audit_events are append-only';
END;
$$;

CREATE TRIGGER audit_events_immutable
    BEFORE UPDATE OR DELETE ON audit_events
    FOR EACH ROW EXECUTE FUNCTION prevent_audit_event_mutation();
