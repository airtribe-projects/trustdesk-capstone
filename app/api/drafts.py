from time import perf_counter
from uuid import uuid4

from fastapi import APIRouter, Depends, HTTPException
from pydantic import BaseModel, Field
from sqlalchemy import select
from sqlalchemy.orm import Session

from app.db.database import get_db
from app.models.models import Approval, AgentRunTrace, DraftReply, Ticket
from app.services.draft_reply import generate_draft


router = APIRouter(tags=["Draft Replies"])


class ReviewRequest(BaseModel):
    reviewer_id: str = Field(min_length=1, max_length=100)
    reason: str | None = Field(default=None, max_length=2000)


@router.post("/tickets/{ticket_id}/draft")
def create_draft(ticket_id: str, db: Session = Depends(get_db)):
    ticket = db.scalars(
        select(Ticket).where(Ticket.ticket_id == ticket_id)
    ).first()

    if ticket is None:
        raise HTTPException(status_code=404, detail="Ticket not found")

    started = perf_counter()
    result = generate_draft(ticket.subject, ticket.body)

    status = result.get("status", "unknown")
    citations = result.get("citations", [])

    trace = AgentRunTrace(
        run_id=str(uuid4()),
        ticket_id=ticket.ticket_id,
        run_type="draft_generation",
        status=status,
        retrieved_doc_ids=[
            citation["doc_id"]
            for citation in citations
            if citation.get("doc_id")
        ],
        tool_calls=[],
        guardrail_results={
            "human_review_required": status != "pending_human_approval",
            "draft_created": bool(result.get("draft")),
            "recommended_action": result.get("recommended_action"),
        },
        latency_ms=int((perf_counter() - started) * 1000),
    )

    try:
        # Save only drafts that are ready for human approval.
        if (
            status == "pending_human_approval"
            and result.get("draft_id")
            and result.get("draft")
        ):
            draft = DraftReply(
                draft_id=result["draft_id"],
                ticket_id=ticket.ticket_id,
                status="pending_human_approval",
                body=result["draft"],
                citations=citations,
            )
            db.add(draft)

        # Save every generation attempt, including review-required results.
        db.add(trace)
        db.commit()

    except Exception:
        db.rollback()
        raise HTTPException(
            status_code=500,
            detail="Unable to save draft and generation trace",
        )

    return {
        "ticket_id": ticket.ticket_id,
        **result,
    }


@router.get("/drafts/pending")
def list_pending_drafts(db: Session = Depends(get_db)):
    drafts = db.scalars(
        select(DraftReply)
        .where(DraftReply.status == "pending_human_approval")
        .order_by(DraftReply.created_at.desc())
    ).all()

    return {
        "total": len(drafts),
        "drafts": [
            {
                "draft_id": d.draft_id,
                "ticket_id": d.ticket_id,
                "status": d.status,
                "body": d.body,
                "citations": d.citations,
                "created_at": d.created_at.isoformat(),
            }
            for d in drafts
        ],
    }


@router.get("/drafts/{draft_id}")
def get_draft(draft_id: str, db: Session = Depends(get_db)):
    draft = db.get(DraftReply, draft_id)

    if draft is None:
        raise HTTPException(status_code=404, detail="Draft not found")

    approvals = db.scalars(
        select(Approval)
        .where(Approval.draft_id == draft_id)
        .order_by(Approval.created_at.desc())
    ).all()

    return {
        "draft_id": draft.draft_id,
        "ticket_id": draft.ticket_id,
        "status": draft.status,
        "body": draft.body,
        "citations": draft.citations,
        "created_at": draft.created_at.isoformat(),
        "approvals": [
            {
                "approval_id": a.approval_id,
                "reviewer_id": a.reviewer_id,
                "decision": a.decision,
                "reason": a.reason,
                "created_at": a.created_at.isoformat(),
            }
            for a in approvals
        ],
    }


def record_review(
    draft_id: str,
    request: ReviewRequest,
    decision: str,
    db: Session,
):
    reviewer_id = request.reviewer_id.strip()

    if not reviewer_id:
        raise HTTPException(
            status_code=422,
            detail="Reviewer ID cannot be empty",
        )

    try:
        # Lock the draft to prevent concurrent review decisions.
        draft = db.scalar(
            select(DraftReply)
            .where(DraftReply.draft_id == draft_id)
            .with_for_update()
        )

        if draft is None:
            raise HTTPException(
                status_code=404,
                detail="Draft not found",
            )

        if draft.status != "pending_human_approval":
            raise HTTPException(
                status_code=409,
                detail=f"Draft has already been reviewed: {draft.status}",
            )

        existing = db.scalar(
            select(Approval).where(
                Approval.draft_id == draft_id
            ).limit(1)
        )

        if existing is not None:
            raise HTTPException(
                status_code=409,
                detail="A review decision already exists",
            )

        approval = Approval(
            approval_id=str(uuid4()),
            draft_id=draft_id,
            reviewer_id=reviewer_id,
            decision=decision,
            reason=request.reason,
        )

        draft.status = decision

        db.add(approval)
        db.commit()
        db.refresh(draft)
        db.refresh(approval)

        return {
            "message": f"Draft {decision} successfully",
            "draft_id": draft.draft_id,
            "status": draft.status,
            "approval_id": approval.approval_id,
            "reviewer_id": approval.reviewer_id,
            "decision": approval.decision,
            "reason": approval.reason,
            "created_at": approval.created_at.isoformat(),
        }

    except HTTPException:
        db.rollback()
        raise
    except Exception:
        db.rollback()
        raise HTTPException(
            status_code=500,
            detail="Unable to record review decision",
        )


@router.post("/drafts/{draft_id}/approve")
def approve_draft(
    draft_id: str,
    request: ReviewRequest,
    db: Session = Depends(get_db),
):
    return record_review(draft_id, request, "approved", db)


@router.post("/drafts/{draft_id}/reject")
def reject_draft(
    draft_id: str,
    request: ReviewRequest,
    db: Session = Depends(get_db),
):
    return record_review(draft_id, request, "rejected", db)