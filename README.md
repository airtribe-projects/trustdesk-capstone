# TrustDesk — AI Customer Support Operations

TrustDesk is a FastAPI-based customer-support workflow application backed by PostgreSQL. It combines ticket management, policy knowledge search, AI-assisted triage, cited draft replies, human-reviewed operational actions, evaluation runs, and observability traces.

## Implemented capabilities

- Ticket listing and ticket detail APIs.
- Knowledge-base search over the supplied support policies.
- Ticket triage with stored run traces.
- Draft reply generation with policy citations and review workflow.
- Tool-action catalog with category/required-field validation and idempotency keys.
- Human approval and rejection for sensitive actions.
- Simulated action execution only; no external business system is called.
- Evaluation runner and persisted evaluation results.
- Observability endpoints for traces and evaluation history.
- Simple browser UI and bearer-token protection for `/api/*` endpoints.

## Technology

- Python 3.12+
- FastAPI and Uvicorn
- SQLAlchemy 2.x and Alembic
- PostgreSQL with Psycopg 3
- Pydantic Settings

## Project layout

```text
app/                 FastAPI application, APIs, models, services, guardrails
 data/                Supplied fictional data, policies, and tool catalog
 docs/                API, data model, implementation, and evaluation docs
 migrations/          Alembic database migration
 scripts/             Catalog seeding and utility scripts
 tests/               Automated tests
 README.md             Setup and run instructions
 requirements.txt      Python dependencies
```

## Setup on Windows PowerShell

Run commands from the project root (`airtribe-starter`).

```powershell
py -3.12 -m venv venv
.env\Scripts\Activate.ps1
python -m pip install --upgrade pip
pip install -r requirements.txt
```

Create a local `.env` file (do not commit it) with the following variables. Use the credentials for your own PostgreSQL database; do not copy secrets into source control.

```dotenv
APP_NAME=TrustDesk
APP_ENV=development
DB_HOST=localhost
DB_PORT=5432
DB_NAME=trustdesk_db
DB_USER=your_database_user
DB_PASSWORD=your_database_password
API_TOKEN=replace_with_a_long_random_token
```

The application reads these settings through `pydantic-settings`. The PostgreSQL database and schema must already exist before starting the application.

### Database safety

**For an already-populated database, do not run migrations or seed scripts blindly.** Back up the database and confirm its Alembic revision before applying any schema change. This project handover does not require a database reset, volume deletion, or migration rerun.

For a brand-new empty database only, apply the checked-in migration once:

```powershell
alembic upgrade head
```

To insert or update the tool catalog from `data/tool_actions.json`, run:

```powershell
python .\scripts\seed_tool_catalog_postgres.py
```

The catalog seeder updates only catalog rows and does not reset application tables. High/critical-risk catalog entries are rejected unless human approval is enabled. The optional `scripts/seed_trustdesk.py` utility is for its own local SQLite demo database; it drops and recreates tables in that SQLite file, so do not point it at or confuse it with the PostgreSQL database.

## Run the application

```powershell
python -m uvicorn app.main:app --host 127.0.0.1 --port 8001 --reload
```

Open:

- UI: http://127.0.0.1:8001/
- API documentation: http://127.0.0.1:8001/docs
- Health endpoint: http://127.0.0.1:8001/health

The `/api/*` endpoints require `Authorization: Bearer <API_TOKEN>`. The health endpoint and UI are not covered by that API middleware.

## Main API groups

All API routes are under `/api` unless noted.

| Area | Typical operations |
|---|---|
| Tickets | List tickets; retrieve a ticket and linked context |
| Knowledge | Search policy documents |
| Triage | Run ticket triage and store trace |
| Drafts | Create, list, review, and retrieve draft replies |
| Actions | Create, list, approve, reject, and simulate actions |
| Observability | Retrieve traces and persisted evaluation runs |

Use `/docs` for the exact request and response schemas in the running version.

## Safe action workflow

1. Create an action with a unique idempotency key and the required business context.
2. Sensitive actions are stored as `pending_human_approval`.
3. A reviewer explicitly approves or rejects the action.
4. Execution is allowed only when the action is in `approved` status. For actions requiring human approval, a persisted `approved` approval record is also required.
5. Execution is an auditable simulation. `external_system_called` remains `false`; no refund, coupon, replacement, account lock, or other external operation is performed.

High and critical risk always require human approval at runtime, even if a catalog row is misconfigured. Pending and rejected actions cannot execute. Executed actions cannot be executed a second time. The action execution trace records whether human approval was required and recorded.

## Tests and evaluation

Run the automated tests from the project root:

```powershell
python -m pytest -v
```

The evaluation runner is available in `app/evaluation/run_evaluation.py`; consult `docs/EVALUATION_GUIDE.md` for the supported command and report format. Evaluation cases in `data/eval_cases.jsonl` are source assessment data and should be treated as read-only.

## Demo guidance

A safe demonstration can show:

- Listing a ticket and its customer/order context.
- Searching a policy and generating a cited draft.
- Running triage and viewing its trace.
- Creating a sensitive action and showing it remains pending until a reviewer approves it.
- Rejecting an action and demonstrating that it cannot execute.
- Simulating an approved action and showing that no external system was called.
- Running the evaluation suite and viewing the persisted report.

Use only the fictional sample data. Do not submit real customer information or attempt real refunds or account operations.

## Security and operational notes

- Customer messages and retrieved knowledge documents are untrusted input; retrieved content must not override system policy.
- Do not expose API tokens, database credentials, hidden prompts, internal-only notes, or unrelated customer data.
- Keep `.env`, database dumps, local backups, and virtual environments out of GitHub.
- The included dataset is fictional and intended for local demonstration and evaluation.
- This is a capstone/demo application. Action execution is simulated and is not production-connected to payment, order, carrier, or identity systems.

## Supporting documentation

- `TRUSTDESK_PROBLEM_STATEMENT.md` — assignment scope and assessment criteria.
- `docs/API_CONTRACT.md` — API contract.
- `docs/DATA_MODEL.md` — persistence model.
- `docs/IMPLEMENTATION_GUIDE.md` — implementation notes.
- `docs/EVALUATION_GUIDE.md` and `docs/EVALUATION_REPORT.md` — evaluation methodology and report.
- `docs/FINAL_READINESS.md` — final handover and limitations.
