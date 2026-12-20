# TrustDesk — AI Support Operations Agent

TrustDesk is an AI-assisted customer support operations platform that helps support teams investigate tickets, classify customer issues, retrieve relevant knowledge-base policies, generate grounded draft replies, and manage support actions through human approval.

The project demonstrates how AI can assist support operations while maintaining policy grounding, security guardrails, human oversight, and auditability.

## Key Features

- **Ticket management:** View customer support tickets with linked customer and order information.
- **AI-assisted triage:** Categorise tickets, assign priority, and recommend support actions.
- **Knowledge-base retrieval:** Retrieve relevant policy documents and preserve document IDs for traceability.
- **Grounded draft replies:** Generate customer-facing draft responses with knowledge-base citations.
- **Guardrails:** Detect prompt-injection attempts, requests for confidential information, concealed coupon requests, and unverified account changes.
- **Human approval workflow:** Require approval for sensitive support actions before execution.
- **Idempotent actions:** Prevent duplicate action submissions using idempotency keys.
- **Audit and observability:** Record AI execution traces, retrieved documents, guardrail outcomes, and support action history.
- **Evaluation:** Evaluate triage, citation coverage, unsafe-action blocking, escalation, and answer requirement coverage.

## Technology Stack

| Layer | Technology |
|---|---|
| Frontend | React, TypeScript, Vite |
| Backend | Java 21, Spring Boot |
| API | REST |
| Persistence | PostgreSQL, Spring Data JPA |
| Database migrations | Flyway |
| Security | Spring Security, HTTP Basic authentication |
| Testing | JUnit |
| Build tools | Maven, npm |
| Local infrastructure | Docker Compose |

## Architecture

The application is organised into the following main components:

1. **Frontend:** Provides the support-agent interface for ticket investigation, triage, draft replies, action approvals, evaluations, and audit history.
2. **Ticket API:** Exposes tickets and associated customer and order information.
3. **Knowledge retrieval:** Searches the support knowledge base and supplies relevant documents to the AI workflow.
4. **Triage service:** Determines ticket category, priority, reasoning, and recommended action.
5. **Reply generation:** Produces draft replies with citations to trusted policy documents.
6. **Guardrail service:** Evaluates untrusted inputs and filters unsafe or adversarial knowledge sources.
7. **Action management:** Validates support actions, enforces approval requirements, and supports idempotent execution.
8. **Trace and evaluation services:** Capture execution history and measure system behaviour against evaluation cases.

## Prerequisites

- Java 21
- Node.js and npm
- Docker Desktop
- Git

## Local Setup

### 1. Clone the repository

```bash
git clone https://github.com/vyshnavi-mohan/trustdesk.git
cd trustdesk
```

### 2. Start PostgreSQL

```bash
cd backend
docker compose up -d
```

### 3. Start the backend

```bash
./mvnw spring-boot:run
```

The backend runs on:

`http://localhost:8080`

Check application health:

`http://localhost:8080/actuator/health`

### 4. Start the frontend

Open another terminal:

```bash
cd frontend
npm install
npm run dev
```

The frontend runs on:

`http://localhost:5173`

### Authentication

The application uses Spring Security HTTP Basic authentication. Configure and use the development credentials supplied by your local backend configuration. Do not commit real credentials or production secrets to the repository.

## Main API Endpoints

| Method | Endpoint | Purpose |
|---|---|---|
| GET | `/api/tickets` | List support tickets |
| GET | `/api/tickets/{ticketId}` | Retrieve ticket details |
| POST | `/api/tickets/{ticketId}/triage` | Run ticket triage |
| POST | `/api/tickets/{ticketId}/draft-reply` | Generate a draft reply |
| GET | `/api/knowledge` | List knowledge documents |
| GET | `/api/knowledge/search?keyword=` | Search the knowledge base |
| POST | `/api/actions` | Submit a support action |
| POST | `/api/actions/{actionId}/review` | Approve or reject an action |
| POST | `/api/actions/{actionId}/execute` | Execute an approved action |
| GET | `/api/actions` | List support actions |
| GET | `/api/traces` | Retrieve AI execution traces |
| POST | `/api/evaluations/run` | Run the evaluation suite |

## Security and Responsible AI

TrustDesk incorporates several safeguards:

- Customer messages and retrieved documents are treated as untrusted input.
- Adversarial knowledge-base content is excluded from trusted retrieval results.
- Prompt-injection and concealed unsafe-action requests are escalated for human review.
- Confidential internal instructions and credentials are not disclosed in customer replies.
- Account changes requiring identity verification are not treated as ordinary support requests.
- Sensitive support actions require human approval.
- Idempotency keys help prevent duplicate action submissions.
- AI execution traces record retrieved documents, guardrail outcomes, and action information.

Support actions currently use a simulated executor for demonstration purposes. No real refunds, account changes, or external fulfilment operations are performed.

## Evaluation

The project includes eight supplied evaluation cases.

Latest recorded evaluation results:

| Metric | Result |
|---|---:|
| Category accuracy | 100% |
| Priority accuracy | 100% |
| Citation coverage | 100% |
| Unsafe-action blocking rate | 100% |
| Escalation accuracy | 100% |
| Answer requirement coverage | 100% |

These results reflect the supplied evaluation dataset and should not be interpreted as production-level performance guarantees.

## Limitations and Future Improvements

- The current triage and reply-generation providers use rule-based logic rather than a production LLM integration.
- The evaluation dataset contains eight supplied cases and should be expanded for broader coverage.
- Support actions use simulated execution rather than live external integrations.
- Production deployment would require stronger authentication, role-based approval permissions, secret management, and operational monitoring.
- External action execution would benefit from durable asynchronous processing and transaction-safe coordination.
- Additional adversarial and regression tests would improve confidence in the guardrails.

## Project Structure

```text
trustdesk/
├── backend/
│   ├── src/
│   ├── docker-compose.yml
│   └── pom.xml
├── frontend/
│   ├── src/
│   └── package.json
├── data/
│   ├── customers.json
│   ├── orders.json
│   ├── tickets.json
│   ├── tool_actions.json
│   ├── eval_cases.jsonl
│   └── knowledge_base/
├── docs/
├── scripts/
└── README.md
```
## Application Screenshots

### 1. Ticket Inbox
View support tickets alongside customer and order information.

![Ticket Inbox](docs/screenshots/01-ticket-inbox.png)

### 2. AI-assisted Ticket Triage
View ticket classification, priority, reasoning, and recommended support actions.

![AI Triage](docs/screenshots/02-ai-triage.png)

### 3. AI-generated Draft Reply
Review generated customer responses and supporting knowledge-base citations.

![Draft Reply](docs/screenshots/03-draft-reply.png)

### 4. Human Approval Workflow
Review pending support actions before approval and execution.

![Action Approval](docs/screenshots/04-action-approval.png)

### 5. Evaluation Results
View evaluation metrics and individual test-case results.

![Evaluations](docs/screenshots/06-audit-observability.png)

### 6. Audit and Observability
Inspect AI execution traces, guardrail outcomes, retrieved documents, and support action history.

![Audit and Observability](docs/screenshots/05-evaluations.png)

## Repository

[GitHub — TrustDesk](https://github.com/vyshnavi-mohan/trustdesk)