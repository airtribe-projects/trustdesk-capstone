CREATE TABLE ticket_messages (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    ticket_id text NOT NULL REFERENCES tickets (ticket_id) ON DELETE CASCADE,
    sender_role text NOT NULL CHECK (sender_role IN ('CUSTOMER', 'AGENT', 'SYSTEM')),
    sender_name varchar(255) NOT NULL,
    body text NOT NULL,
    trace_id uuid REFERENCES ai_traces (id) ON DELETE SET NULL,
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX idx_ticket_messages_ticket_created_at
    ON ticket_messages (ticket_id, created_at, id);

INSERT INTO ticket_messages (ticket_id, sender_role, sender_name, body, created_at)
SELECT ticket.ticket_id, 'CUSTOMER', customer.name, ticket.body, ticket.created_at
FROM tickets ticket
JOIN customers customer ON customer.customer_id = ticket.customer_id;
