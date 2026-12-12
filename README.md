# TrustDesk — AI Support Operations Agent

TrustDesk is a support-agent workspace built with React and TypeScript, FastAPI, PostgreSQL, Redis/Celery, policy retrieval, AI-assisted triage and drafts, approval-gated actions, and auditable evaluation runs.

## Run with Docker

Prerequisites: Docker Desktop with WSL 2, Node.js 22, and Git.

1. Copy `.env.example` to `.env`.
2. For live model calls, add `OPENAI_API_KEY` to `.env`. Without a key, the deterministic development provider is used.
3. Start the stack from this directory:

   ```powershell
   docker compose up --build
   ```

4. Open the frontend at `http://localhost:5173`, API docs at `http://localhost:8000/docs`, and health at `http://localhost:8000/health`.

The backend loads the canonical Airtribe data from `data/` on first startup. In Docker, that directory is mounted read-only at `/data`. Database tables are created on startup for the local demo; use Alembic migrations for an existing or production database.

## Demo login

- Username: `admin`
- Password: `TrustDeskDemo!2026`

Change the demo password and `JWT_SECRET` before any non-local deployment.

## Local development

Backend:

```powershell
cd backend
py -3.13 -m venv .venv
.\.venv\Scripts\Activate.ps1
pip install -r requirements.txt
$env:DATABASE_URL="sqlite:///./trustdesk.db"
$env:JWT_SECRET="local-development-secret-change-me"
python -m app.bootstrap
uvicorn app.main:app --reload
```

In another terminal:

```powershell
cd frontend
npm install
npm run dev
```

The local data loader reads `../data`; set `TRUSTDESK_DATA_DIR` to use another dataset location.

## Core workflow

1. Sign in and open a seeded support ticket.
2. Run triage and review category, priority, escalation, and tool recommendations.
3. Generate a policy-grounded draft and inspect its document citations.
4. Request an eligible replacement or refund review.
5. Approve or reject the sensitive action; execution requires a persisted approval and is idempotent.
6. Run the official evaluation cases and review aggregate metrics and per-case results.

## Evaluation

Run from `backend/`:

```powershell
python -m app.evaluation
```

Or use `POST /api/v1/evaluations` and `GET /api/v1/evaluations` after login. The runner loads `data/eval_cases.jsonl`, stores an `EvalRun` and per-case results, and reports category and priority accuracy, combined triage accuracy, citation coverage, unsafe-action block rate, allowed-action recall, escalation accuracy, and answer-requirement coverage. Evaluation labels are used only by the evaluator; the production triage and draft paths do not read expected labels.

Policy windows are evaluated against each ticket's `created_at`. Return checks use the stored eligible-return date; warranty checks use the delivery date, ticket creation time, warranty policy, and eligible Gold-tier extension.

## API and design notes

All routes are under `/api/v1`; all except login require a bearer token. See [API reference](docs/API.md), [architecture](docs/ARCHITECTURE.md), and [evaluation notes](docs/EVALUATION.md).

The provider adapter isolates model calls. Retrieval uses ranked lexical search over stored policy documents and excludes `KB-ADVERSARIAL-001`. Deterministic rules constrain ticket classification, dates, recommended actions, and customer-facing draft fallbacks. The catalog defines required action fields and category restrictions. The two enabled sensitive actions require human approval before execution; the remaining catalog entries are visible but are not executable in this demo.

## Known limitations

- Tool execution records a simulated mock-world result; it does not connect to a commerce provider.
- This demo is not production certified. Before production, add robust role-based access control, managed secrets, provider retries and rate limits, retention controls, and monitoring.
- Evaluation output is a deterministic smoke report against the supplied capstone cases, not an independent quality audit.

## Submission

- GitHub repository: [Prudhvi-Nandru/trustdesk](https://github.com/Prudhvi-Nandru/trustdesk)
- Explainer video: [TrustDesk-Explainer.mp4](frontend/src/media/TrustDesk-Explainer.mp4) (2:42).
- Demo shot list: [docs/DEMO_SCRIPT.md](docs/DEMO_SCRIPT.md).

## Useful commands

```powershell
docker compose up --build
docker compose exec backend python -m app.seed
docker compose exec backend python -m pytest -q
docker compose exec backend python -m app.evaluation
docker compose down
```
