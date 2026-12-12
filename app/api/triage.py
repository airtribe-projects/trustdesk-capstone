from time import perf_counter
from uuid import uuid4

from fastapi import APIRouter, Depends, HTTPException
from sqlalchemy import select
from sqlalchemy.orm import Session

from app.db.database import get_db
from app.models.models import AgentRunTrace, Ticket
from app.services.triage import triage_ticket

router = APIRouter(prefix="/tickets", tags=["AI Triage"])


@router.post("/{ticket_id}/triage")
def run_triage(ticket_id: str, db: Session = Depends(get_db)):
    ticket = db.scalars(
        select(Ticket).where(Ticket.ticket_id == ticket_id)
    ).first()

    if ticket is None:
        raise HTTPException(status_code=404, detail="Ticket not found")

    started = perf_counter()

    result = triage_ticket(ticket.subject, ticket.body)

    trace = AgentRunTrace(
        run_id=str(uuid4()),
        ticket_id=ticket.ticket_id,
        run_type="ticket_triage",
        status=(
            "escalation_required"
            if result.get("escalation")
            else "completed"
        ),
        retrieved_doc_ids=result.get("recommended_doc_ids", []),
        tool_calls=[
            {
                "type": "recommended_action",
                "name": action,
                "executed": False,
            }
            for action in result.get("recommended_actions", [])
        ],
        guardrail_results={
            **(result.get("guardrails") or {}),
            "triage_details": {
                "category": result.get("category"),
                "priority": result.get("priority"),
                "explanation": (
                    result.get("explanation") or result.get("reason")
                ),
            },
        },
        latency_ms=int((perf_counter() - started) * 1000),
    )

    try:
        db.add(trace)
        db.commit()
    except Exception:
        db.rollback()
        raise HTTPException(
            status_code=500,
            detail="Unable to save triage run trace",
        )

    return {
        "ticket_id": ticket.ticket_id,
        **result,
    }