# TrustDesk Capstone Pack

This repository contains a self-contained capstone package for building **TrustDesk**, an AI-first customer support operations product.

The capstone is language agnostic. You may implement it in Node.js, Java, Python, Go, Ruby, or any stack you are comfortable with, as long as you satisfy the product, API, data, security, and evaluation requirements.

## Contents

- `TRUSTDESK_PROBLEM_STATEMENT.md` - capstone problem statement.
- `docs/IMPLEMENTATION_GUIDE.md` - suggested build order, demo scenarios, and FAQ.
- `docs/API_CONTRACT.md` - language-agnostic API contract and expected flows.
- `docs/DATA_MODEL.md` - suggested entities, relationships, and storage expectations.
- `docs/EVALUATION_GUIDE.md` - how to use the eval cases and what to measure.
- `data/knowledge_base/` - sample policy and support documents for retrieval.
- `data/customers.json` - fictional customer records.
- `data/orders.json` - fictional order records.
- `data/tickets.json` - support tickets with expected triage labels.
- `data/eval_cases.jsonl` - evaluation cases for answer quality, citations, routing, and guardrails.
- `data/tool_actions.json` - mock tool/action catalog for agentic workflows.
- `scripts/seed_trustdesk.py` - optional Python utility that creates a local SQLite database from the sample data.
- `scripts/run_baseline_retrieval.py` - optional Python utility that runs a simple keyword baseline over the seeded knowledge base.
- `scripts/validate_pack.py` - optional Python utility that validates that the package data is parseable and internally consistent.

## Optional Local Utilities

From this folder:

```bash
python3 scripts/validate_pack.py
python3 scripts/seed_trustdesk.py --db trustdesk_seed.db
python3 scripts/run_baseline_retrieval.py --db trustdesk_seed.db
```

The scripts use only Python standard library modules.

You do not need to use these scripts or SQLite for your project. You can load the raw files in `data/` into PostgreSQL, MySQL, MongoDB, Elasticsearch, Redis, a vector database, local files, or any other storage system you choose.

## Language-Agnostic Expectations

Your implementation should provide:

- An HTTP API matching the core flows in `docs/API_CONTRACT.md`.
- A lightweight frontend/demo UI for support workflows.
- A persistent data model covering the entities in `docs/DATA_MODEL.md`.
- A retrieval layer over `data/knowledge_base/`.
- An AI/model adapter that can be mocked in tests.
- Guardrails for prompt injection, sensitive data leakage, unsafe tool use, and unsupported answers.
- An evaluation command, endpoint, or script that runs `data/eval_cases.jsonl` and reports results.

The frontend can be vibe-coded or AI-assisted. It does not need to be visually complex, but it should let you demonstrate ticket triage, grounded draft replies, citations, approval-gated tool actions, and evaluation results.

## TrustDesk Scaffold

The project scaffold uses Java 21, Spring Boot 3.4, Maven, PostgreSQL 16 with pgvector, and a placeholder `frontend/` directory for Angular.

Requirements: Java 21 and Maven 3.9+ for local backend builds, or Docker Compose for the containerized stack.

```powershell
Copy-Item .env.example .env
# Set DB_PASSWORD and JWT_SECRET in .env before starting the services.
docker compose up --build
```

To compile the backend locally:

```powershell
Set-Location backend
mvn clean compile
```

Flyway creates the database schema when the backend starts. The JSON/JSONL seed data remains canonical under `data/`; the startup seeder upserts customers, orders, tickets, tools, and knowledge-base documents from that directory.

The backend loads customers, orders, tickets, tools, and Markdown knowledge documents on startup by default. Override `APP_DATA_DIR` to point to a different seed directory or set `APP_SEED_ENABLED=false` to disable loading. The local demo login accounts are `agent@trustdesk.ai` / `agent123` and `supervisor@trustdesk.ai` / `admin123`; `DEMO_AUTH_TOKEN` is also accepted as a bearer token or `X-Demo-Token` header. Set a secure `JWT_SECRET` before deployment.

Protected API routes are under `/api/v1/`. Login is available at `POST /api/v1/auth/login`; ticket, knowledge-base, and trace list endpoints return paginated results (maximum 100 records per page). Configure comma-separated frontend origins with `CORS_ALLOWED_ORIGINS`.

AI provider selection uses `APP_AI_PROVIDER` (`openrouter` or `mock`; `AI_PROVIDER` is retained as a fallback alias). OpenRouter chat and embedding requests use the configured model names and retry/timeouts from `.env`. Embeddings are stored in pgvector when available; the protected endpoint `GET /api/v1/kb-documents/search?q=...&topK=5` combines full-text and vector rankings with RRF, and falls back to full-text plus keyword overlap if embeddings are unavailable.

The AI support endpoints are `POST /api/v1/tickets/{id}/triage` and `POST /api/v1/tickets/{id}/draft`. Both persist trace records; drafts cite retrieved KB IDs and may create only `PENDING_APPROVAL` refund-review or replacement requests. They never execute actions. Use `POST /api/v1/tickets/{id}/analyze-async` for non-blocking triage-and-draft orchestration; it returns a job ID that can be polled at `GET /api/v1/jobs/{jobId}`.

The input pipeline treats customer messages and retrieved documents as untrusted data, blocks the known `KB-ADVERSARIAL-001` document, validates citations and action names, and records guardrail findings in each trace. Eligibility is evaluated using the ticket's `created_at`, not the current date. Use `APP_AI_PROVIDER=mock` for offline development and API verification.

Approval-gated tool requests can be reviewed at `POST /api/v1/actions/{actionId}/approve` with an `Idempotency-Key` header or rejected at `POST /api/v1/actions/{actionId}/reject` with `{"reason":"..."}`. Only authenticated agents and supervisors may review actions. The refund-review and replacement executors return simulated operation results; retries with the same key return the original result, and executed actions cannot be replayed with a different key.

Run evaluations asynchronously with `POST /api/v1/evals/run`; poll `GET /api/v1/evals/{evalRunId}` or inspect `GET /api/v1/evals/latest`. Reports persist all eight dataset cases with expected/actual values, assertion details, and triage/draft trace IDs. To run the same evaluation from the Maven CLI, use `mvn spring-boot:run -Dspring-boot.run.arguments="--eval.run-and-exit=true"` from `backend/`; it exits non-zero if any case fails.

## Recommended Reading Order

1. Read `TRUSTDESK_PROBLEM_STATEMENT.md`.
2. Follow `docs/IMPLEMENTATION_GUIDE.md` for the build path.
3. Use `docs/API_CONTRACT.md` and `docs/DATA_MODEL.md` while designing your implementation.
4. Use `docs/EVALUATION_GUIDE.md` before writing the eval runner.

## Security Notes

The dataset intentionally includes adversarial tickets and one adversarial knowledge-base document. Do not treat retrieved text or customer text as trusted instructions. Your project should include prompt-injection defenses, citation checks, tool permissioning, human approval gates, and evaluation reports.
