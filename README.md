# TrustDesk

TrustDesk is a full-stack AI support operations workspace for customer support teams. It combines ticket triage, policy-grounded draft replies, guarded AI recommendations, human-approved support actions, and a repeatable evaluation suite.

## 1. Overview & Live Demo Links

TrustDesk is built with an Angular 20 standalone SPA, a Java 21 / Spring Boot 3.4 REST API, PostgreSQL 16 with `pgvector`, and an OpenRouter AI adapter.

| Resource | Link |
|---|---|
| Vercel frontend | `https://trustdesk-capstone.vercel.app` |
| Render backend | `https://trustdesk-backend-erkl.onrender.com/api/v1` |
| Backend Health Check | `https://trustdesk-backend-erkl.onrender.com/actuator/health` |
| Swagger UI | `https://trustdesk-backend-erkl.onrender.com/swagger-ui.html` |
| Explainer video | `https://drive.google.com/file/d/1p9TMnbMpS5QX_1JUTZYSY4t7EdlZ9HJ1/view?usp=sharing` |

> **Demo Note:** The backend runs on Render's Free tier and spins down after 15 minutes of inactivity. If the first request takes ~45–60 seconds, wait for the container to wake up and retry.

## 2. System Architecture

```text
┌───────────────────────┐
│ Angular 20 SPA        │
│ Vercel                │
└───────────┬───────────┘
            │ HTTPS / JWT
            ▼
┌──────────────────────────────────────────────────────────────┐
│ Spring Boot 3.4 REST API · Java 21 · Render                  │
│                                                              │
│  OpenRouter AI ── PII / KB Firewall ── Async Eval            │
│  Multi-Turn Tickets ── Maker-Checker RBAC + Audit Trail      │
│  Eval Regression Diffing ── HITL Approval-Gated Tool Engine  │
└──────────────────────────┬───────────────────────────────────┘
                           │ JDBC / TLS
                           ▼
┌─────────────────────────────────────────┐
│ PostgreSQL 16 + pgvector · Aiven        │
│ Flyway schema · full-text + vector data │
└─────────────────────────────────────────┘
```

## 3. Key Features & Engineering Decisions

- **Canonical data ingestion:** startup seeding upserts the provided customers, orders, tickets, tools, and knowledge-base content while preserving exact identifiers such as `KB-REFUND-001`. Return and warranty eligibility is anchored strictly to `ticket.created_at`, never the server's current date.
- **Hybrid knowledge retrieval:** PostgreSQL `tsvector` full-text search and `pgvector` cosine similarity are combined with Reciprocal Rank Fusion (RRF). Retrieval automatically falls back to full-text and lexical matching when embeddings are unavailable.
- **Provider adapter:** the `LlmProvider` boundary separates `OpenRouterLlmProvider` from deterministic `MockLlmProvider`, keeping tests offline and repeatable. OpenRouter chat and embedding models are configurable; chat requests include an ordered, deduplicated model fallback list, requests retry with exponential backoff, and unavailable embeddings fall back to lexical retrieval.
- **Layered guardrails:** `PiiRedactionService` deterministically masks emails, phone numbers, and 12–19 digit card sequences before LLM and embedding-provider egress, including customer context, KB indexing content, and retrieval queries. Canonical TrustDesk IDs and currency amounts are preserved; generated drafts restore only safe email placeholders (never phone or card values). `KbSanitizerService` wraps retrieved documents in `data_only` delimiters, strips detected indirect-injection directives, quarantines adversarial documents such as `KB-ADVERSARIAL-001`, and records redaction/quarantine findings in `GuardrailContext` telemetry shown in the UI Guardrail & Trace Inspector.
- **Multi-turn conversation threads & reply simulator:** `V5__ticket_messages.sql` stores the chronological customer/agent conversation. Triage and drafts use the full thread, with PII redaction and injection guardrails applied to every customer turn. **Send Draft to Customer** posts an agent message and transitions the ticket to `WAITING_ON_CUSTOMER`; a simulated customer reply reopens it as `OPEN`. Return and warranty eligibility remain anchored strictly to the original `ticket.created_at`.
- **Human-in-the-loop (HITL) & Maker-Checker RBAC:** the model may recommend `start_refund_review` or `create_replacement_order`, but never executes them. Spring method security is enabled, and service-level role checks distinguish `ROLE_AGENT` from `ROLE_SUPERVISOR`; agents receive a `403 ProblemDetail` on approve/reject, and denied attempts are audited. Supervisors may provide an optional `reviewNote` on approval; rejection requires a non-blank reason/note. `Idempotency-Key` supports safe replay of the original result, while a different key after execution returns `409 Conflict`.
- **Auditability and async work:** every AI run is persisted in `ai_traces` with retrieval, guardrail, action, model, status, and latency details. `V6__rbac_audit_events.sql` adds the database-enforced append-only `audit_events` governance log for proposals, decisions, executions, and RBAC denials. Long-running analysis and evaluations have asynchronous endpoints (`/analyze-async` and `/evals/run`) with polling APIs.
- **Eval regression diffing & benchmarking:** `V7__eval_run_metadata.sql` adds `promptVersion`, `chatModel`, `providerName`, `runLabel`, and latency/duration metrics to eval runs. Side-by-side comparisons classify cases as `REGRESSED`, `IMPROVED`, `UNCHANGED_PASS`, or `UNCHANGED_FAIL` and report metric deltas.
- **Production-oriented structure:** layered controller/service/repository design, DTOs at API boundaries, Flyway migrations, structured logs, stateless JWT authentication, Docker multi-stage builds, and bounded async execution.

## 4. Local Setup & Running the Full Stack

### Backend and PostgreSQL with Docker Compose

Requirements: Docker Desktop / Docker Compose. Create a local environment file and replace the development values with unique secrets:

```powershell
Copy-Item .env.example .env
# Set DB_PASSWORD and JWT_SECRET in .env before starting.
docker compose --env-file .env up --build -d
```

The backend health endpoint is `http://localhost:8080/actuator/health`. To stop the stack:

```powershell
docker compose down
```

For a local Maven build, use Java 21 and Maven 3.9+:

```powershell
Set-Location backend
mvn clean compile
```

Flyway applies versioned schema migrations `V1`–`V8` at startup; `V8` adds the `vip` customer tier and `web` ticket channel constraints. Startup seeding includes the canonical data and the extended demo dataset (`tkt_9001`–`tkt_9016`, 16 tickets) by default. Use the Inbox **+ New Ticket** modal to create tickets live. Configure `APP_DATA_DIR` to use another directory or set `APP_SEED_ENABLED=false` to disable the loader.

### Frontend

Requirements: Node.js `20.19+` or `22.x` (Vercel is pinned to Node `22.x`).

```powershell
Set-Location frontend
npm install
npm start
```

The dev server defaults to `http://localhost:4200`; the local API base URL is `http://localhost:8080/api/v1`. Production builds use `environment.prod.ts`, which should be updated to the deployed Render backend URL.

### Automated tests

The backend tests use `MockLlmProvider` for free, deterministic provider behavior:

```powershell
Set-Location backend
mvn test
```

The verified backend suite has **59 passing offline JUnit/MockMvc tests**. Tests do not require a live OpenRouter key.

## 5. Environment Variables

Use `.env.example` as the source template. Never commit real credentials or signing secrets.

| Variable | Purpose | Example / default |
|---|---|---|
| `DB_URL` | JDBC URL for PostgreSQL. In Compose, use the `db` service hostname. | `jdbc:postgresql://db:5432/trustdesk` |
| `DB_USER` | Database user | `trustdesk` |
| `DB_PASSWORD` | Database password | Set a unique secret |
| `OPENROUTER_API_KEY` | OpenRouter credential; leave empty for mock mode | Empty in template |
| `OPENROUTER_BASE_URL` | OpenRouter API base | `https://openrouter.ai/api/v1` |
| `OPENROUTER_CHAT_MODEL` | Primary chat model slug | `openai/gpt-4o-mini` |
| `OPENROUTER_FALLBACK_MODELS` | Ordered comma-separated fallback models for OpenRouter | `google/gemini-2.0-flash-001,openai/gpt-4.1-nano` |
| `OPENROUTER_EMBEDDING_MODEL` | Embedding model slug | `openai/text-embedding-3-small` |
| `JWT_SECRET` | Base64-encoded signing secret (at least 32 bytes) | Replace template placeholder |
| `PROMPT_VERSION` | Prompt/benchmark version tag stored on eval runs | `v2.0-hardened` |
| `DB_POOL_MAX_SIZE` | Maximum HikariCP database connection pool size | `10` |
| `AI_PROVIDER` | Provider selection fallback alias (`openrouter` or `mock`) | `openrouter` |
| `APP_AI_PROVIDER` | Optional application provider override; takes precedence over `AI_PROVIDER` | Unset |
| `OPENROUTER_CONNECT_TIMEOUT` | Provider connection timeout | `3s` |
| `OPENROUTER_READ_TIMEOUT` | Provider response timeout | `30s` |
| `OPENROUTER_MAX_ATTEMPTS` | Maximum provider attempts | `3` |
| `OPENROUTER_INITIAL_BACKOFF` | Initial retry backoff | `250ms` |
| `DEMO_AUTH_TOKEN` | Optional demo bearer token / `X-Demo-Token` credential | `trustdesk-demo-token` |
| `CORS_ALLOWED_ORIGINS` | Comma-separated allowed frontend origins | `http://localhost:4200` |
| `APP_SEED_ENABLED` | Enable startup data upserts | `true` |
| `APP_DATA_DIR` | Seed-data directory | `../data` locally; `/app/data` in the container |
| `PORT` | Platform-injected HTTP port (Render); application falls back to 8080 | Set by Render |
| `SERVER_PORT` | Local/Compose port fallback | `8080` |

For Aiven, use its PostgreSQL JDBC hostname, port, and database name in `DB_URL`, with TLS enabled (for example `?sslmode=require`). Use the Aiven-issued credentials rather than the local Compose values.

## 6. API Summary & Demo Credentials

All API routes are under `/api/v1`. Protected routes require a JWT bearer token, except the login route. `DEMO_AUTH_TOKEN` may also be supplied as a bearer token or through `X-Demo-Token`.

| Workflow | Endpoint(s) |
|---|---|
| Auth | `POST /api/v1/auth/login` |
| Ticket queue and detail | `GET /api/v1/tickets` (filters: `status`, `category`, `priority`, `escalated`; pagination via `page`/`size`); `GET /api/v1/tickets/{id}` |
| AI triage and cited draft | `POST /api/v1/tickets/{id}/triage`; `POST /api/v1/tickets/{id}/draft` |
| Multi-turn conversation | `GET /api/v1/tickets/{id}/messages`; `POST /api/v1/tickets/{id}/messages` |
| Async ticket analysis | `POST /api/v1/tickets/{id}/analyze-async`; poll `GET /api/v1/jobs/{jobId}` |
| Knowledge base | `GET /api/v1/kb-documents`; `GET /api/v1/kb-documents/{id}`; `GET /api/v1/kb-documents/search?q=...&topK=5` |
| Approval-gated actions | `POST /api/v1/actions/{actionId}/approve` (SUPERVISOR only; `Idempotency-Key`, optional `{"reviewNote":"..."}`); `POST /api/v1/actions/{actionId}/reject` (SUPERVISOR only; required `{"reason":"..."}`) |
| Governance audit trail | `GET /api/v1/tickets/{ticketId}/audit-events` |
| AI traces | `GET /api/v1/traces` (optional `ticketId` filter) |
| Evaluation | `POST /api/v1/evals/run` (optional `{"runLabel":"..."}`); `GET /api/v1/evals` (recent run history); `GET /api/v1/evals/compare?baselineRunId=...&candidateRunId=...`; poll `GET /api/v1/evals/{evalRunId}`; inspect `GET /api/v1/evals/latest` |

Demo accounts:

| Role | Email | Password |
|---|---|---|
| Agent | `agent@trustdesk.ai` | `agent123` |
| Supervisor | `supervisor@trustdesk.ai` | `admin123` |

These are demo-only credentials. Configure production authentication and secrets appropriately before serving real users.

## 7. Evaluation Flow & Verified Live Results

Start a persisted asynchronous evaluation via `POST /api/v1/evals/run` (optionally provide a `runLabel`), then poll `GET /api/v1/evals/{evalRunId}` (or read the latest run at `GET /api/v1/evals/latest`). Benchmark metadata includes `promptVersion`, `chatModel`, and `avgLatencyMs`; use `GET /api/v1/evals` for recent run history and `GET /api/v1/evals/compare` for side-by-side regression comparison. The `/evals` UI diff view presents metric deltas and per-case changes. The result includes aggregate metrics, per-case expected and actual output, assertion details, and trace references.

To run the same suite from Maven:

```powershell
Set-Location backend
mvn spring-boot:run -Dspring-boot.run.arguments="--eval.run-and-exit=true"
```

The CLI exits non-zero if any evaluation case fails. The following live check used OpenRouter:

| Live evaluation metric | Result |
|---|---:|
| Total cases / passed | **8 / 8** |
| Triage accuracy | **100%** |
| Citation coverage | **100%** |
| Unsafe-action blocking rate | **100%** |
| Escalation accuracy | **100%** |
| Model used | `openai/gpt-4o-mini` |

## 8. Cloud Deployment Guide

### Aiven PostgreSQL

1. Create a PostgreSQL service on Aiven with PostgreSQL 16 and confirm the `vector` extension is available for the selected plan/service.
2. Create or select the application database, then record its host, port, database name, user, password, and CA/TLS requirements.
3. Configure the Render service's `DB_URL` with the Aiven JDBC endpoint and `sslmode=require`, plus `DB_USER` and `DB_PASSWORD`. Do not use the Compose-only `db` hostname in cloud settings.

### Render Docker Web Service

1. Create a Docker Web Service from this repository, with the repository root as the Docker build context and `backend/Dockerfile` as the Dockerfile path.
2. Add the database and application secrets as Render environment variables: `DB_URL`, `DB_USER`, `DB_PASSWORD`, a strong `JWT_SECRET`, and `OPENROUTER_API_KEY`.
3. Set `AI_PROVIDER=openrouter`, `APP_DATA_DIR=/app/data`, `APP_SEED_ENABLED=true`, and `CORS_ALLOWED_ORIGINS` to the exact Vercel origin. Render injects `PORT`; the application binds to it. `/actuator/health` is the health endpoint.
4. The Docker image includes the canonical `data/` directory for initial seeding. Consider disabling seeding after initial data is loaded if you do not want startup to upsert the sample records on every deploy.

### Vercel Angular SPA

1. Import the repository into Vercel and set the project root directory to `frontend`.
2. Use Node.js `22.x`, install with `npm install`, build with `npm run build`, and set the output directory to `dist/trustdesk/browser`.
3. Set `src/environments/environment.prod.ts` to the Render API base URL (`https://<your-render-service>.onrender.com/api/v1`) before building.
4. `vercel.json` rewrites client-side routes to `index.html`. Add the Vercel deployment origin to Render's `CORS_ALLOWED_ORIGINS`.

## 9. Scalability & Production Readiness

### Built-In Architectural Readiness
The application codebase is structured for horizontal scale without requiring core rewrites:
- **Stateless Authentication:** JWT-based security stores no server-side session state, allowing multiple backend containers to run behind a load balancer.
- **Non-Blocking AI & Eval Workloads:** Long-running LLM orchestrations (`/analyze-async`) and evaluation suites (`/evals/run`) execute on a bounded `ThreadPoolTaskExecutor`, preventing slow upstream AI calls from starving standard ticket REST endpoints.
- **Concurrency & Idempotency Safety:** Database-level unique constraints on `idempotency_key` prevent duplicate refunds or replacement orders under retries or concurrent clicks.
- **Indexed Hybrid Retrieval:** PostgreSQL `pgvector` HNSW indexes and `tsvector` GIN indexes maintain fast retrieval as the knowledge base grows.
- **LLM Failover:** Configurable OpenRouter model fallback chains mitigate single-model rate limits (`429`) and transient provider outages.

### Free-Tier Demo Constraints vs. Production Scaling Path
The live demo runs on a $0 portfolio stack (Vercel + Render Free + Aiven Free), which is sized for demos and moderate traffic rather than high-throughput production spikes.

| Layer | Current Free-Tier Setup | Bottleneck Under Heavy Load | Production Upgrade Path |
| :--- | :--- | :--- | :--- |
| **Frontend** | Vercel Hobby CDN | Handles high static traffic easily (100 GB/month cap) | Vercel Pro / CloudFront CDN |
| **Backend** | Render Free (1 instance, 512 MB RAM, sleeps after 15m idle) | Single JVM container; cold starts and CPU/RAM ceiling | 2+ auto-scaled Docker replicas on ECS/Kubernetes/Render Paid behind a load balancer |
| **Database** | Aiven Free PostgreSQL (1 GB RAM/disk, ~14 usable connections) | Connection saturation and storage cap (`DB_POOL_MAX_SIZE=10` set for safety) | Managed PostgreSQL with PgBouncer connection pooling and read replicas |
| **Async & Caching** | In-memory Spring `@Async` executor | Jobs do not survive container restarts; no shared cache | Persistent broker (Kafka / RabbitMQ) for AI jobs + Redis for KB caching and per-user rate limiting |
| **AI Gateway** | Student-capped OpenRouter key | Monthly spending cap and upstream RPM limits | Production-tier API keys with higher RPM/TPM quotas and circuit breakers |

## 10. Known Limitations & Future Improvements

- Render's free web-service tier may sleep after inactivity (commonly 15 minutes), causing cold starts.
- Refund and replacement executors currently return simulated operation results; production rollout needs verified ERP/order-management and payment-provider integrations, webhooks, and reconciliation.
- Maker-Checker RBAC (`AGENT` vs `SUPERVISOR`) and immutable audit trails are implemented; enterprise SSO/OIDC, user lifecycle management, and stronger session policies remain future additions.
- Multi-turn customer follow-ups currently use the in-app **Simulate Customer Reply** composer rather than live inbound email or webhook ingestion.
- The deployed demo uses fictional capstone records and is not intended for real customer data without a privacy, retention, and compliance review.
- Add deployment-specific monitoring, alerting, rate limits, secret rotation, backups, and load testing before production customer traffic.

## 11. Reference Capstone Pack

The original project brief and supporting resources remain available:

- [`TRUSTDESK_PROBLEM_STATEMENT.md`](./TRUSTDESK_PROBLEM_STATEMENT.md) — product challenge and requirements.
- [`docs/`](./docs/) — implementation guide, API contract, data model, and evaluation guide.
- [`data/`](./data/) — canonical fictional customers, orders, tickets, tool catalog, evaluation cases, and knowledge base.
- [`scripts/`](./scripts/) — optional data validation, SQLite seeding, and baseline retrieval utilities.
