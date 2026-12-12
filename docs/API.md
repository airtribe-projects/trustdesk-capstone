# API reference

Base path: `/api/v1`. Every route requires `Authorization: Bearer <token>` except login.

## Authentication and tickets

- `POST /auth/login` — `{ "username": "admin", "password": "…" }`
- `GET /auth/me`
- `GET /dashboard/summary`
- `GET /tickets?search=&status=` — includes linked customer and order context.
- `GET /tickets/{ticket_id}`
- `POST /tickets/{ticket_id}/triage`
- `POST /tickets/{ticket_id}/draft-reply`
- `GET /tickets/{ticket_id}/drafts`

## Knowledge and tools

- `POST /documents/ingest` — `{ "doc_id", "title", "content", "audience?", "unsafe?" }`; stable IDs are upserted. `KB-ADVERSARIAL-001` is always unsafe.
- `GET /documents`
- `GET /documents/search?q=...` — safe ranked documents only.
- `GET /tool-catalog` — canonical tool catalog, allowed categories, required fields, risk, and approval rules.

## Actions and audit

- `POST /actions` — `{ "ticket_id", "tool_name", "payload", "idempotency_key" }`. The demo enables `start_refund_review` and `create_replacement_order`; both validate catalog fields, ticket category, order linkage, policy windows, and require approval.
- `GET /actions?status=`
- `POST /actions/{id}/approve` — `{ "decision": "approved", "reason": "…" }`
- `POST /actions/{id}/reject` — `{ "decision": "rejected", "reason": "…" }`
- `POST /actions/{id}/execute` — refuses execution without persisted human approval; repeat execution is idempotent.
- `GET /traces?ticket_id=`
- `POST /evaluations`
- `GET /evaluations`

FastAPI Swagger UI is available at `/docs`.
