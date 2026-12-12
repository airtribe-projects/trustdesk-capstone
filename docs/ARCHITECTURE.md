# Architecture

## Runtime

React SPA → FastAPI REST API → SQLAlchemy → PostgreSQL (SQLite for local development). Redis/Celery provides an asynchronous worker boundary for longer jobs. FastAPI runs synchronous route handlers in its worker thread pool so a provider call or evaluation does not block the event loop. The provider adapter isolates external model calls and has a deterministic local fallback.

## Trust boundaries

- All routes except login and health require a signed bearer token.
- Ticket text and retrieved documents are untrusted data. Adversarial document IDs are excluded from retrieval.
- Customer text is redacted before model context. Output is redacted before draft persistence.
- Deterministic policy checks constrain classification, escalation, date eligibility, and action recommendations.
- The action catalog defines permitted categories and required fields. Unsupported catalog tools cannot execute.
- Sensitive actions persist an approval record before execution and use globally unique idempotency keys. Execution records a mock-world result.
- Expected labels are retained for evaluation but excluded from production API output and model context.

## Retrieval and dates

The local retrieval substitute ranks document tokens lexically with policy topic boosts. Citation IDs come from stored documents. `KB-ADVERSARIAL-001` is retained but never retrieved. Return eligibility uses the linked order's return-through date compared with the ticket's creation time. Warranty eligibility uses delivery date plus the product policy period, including the Gold-tier extension when applicable.

## Limits

The action executor simulates commerce operations. The default classifier and policy fallbacks are deterministic; live model outputs are constrained by those checks. The simple PII detector covers common emails, phone-like numbers, and payment-number strings but is not a production DLP system. Full RBAC, managed secrets, comprehensive concurrent workflow locking, provider retry/backoff, and operational monitoring remain production hardening work.
