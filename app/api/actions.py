from typing import Any

from fastapi import APIRouter, Depends
from pydantic import BaseModel, Field
from sqlalchemy import select
from sqlalchemy.orm import Session

from app.db.database import get_db
from app.models.models import ToolActionRequest
from app.services.actions import (
    action_dict, create_action, review_action, execute_action,
)

router = APIRouter(prefix="/actions", tags=["Operational Actions"])


class ActionCreateRequest(BaseModel):
    ticket_id: str
    tool_name: str
    category: str
    payload: dict[str, Any] = Field(default_factory=dict)
    idempotency_key: str = Field(min_length=1, max_length=255)


class ActionReviewRequest(BaseModel):
    reviewer_id: str = Field(min_length=1, max_length=100)
    reason: str | None = None


@router.post("")
def request_action(request: ActionCreateRequest, db: Session = Depends(get_db)):
    action = create_action(
        db, request.ticket_id, request.tool_name,
        request.category, request.payload, request.idempotency_key,
    )
    return {
        "message": "Action request processed",
        **action_dict(action),
    }


@router.get("")
def list_actions(ticket_id: str | None = None, db: Session = Depends(get_db)):
    query = select(ToolActionRequest).order_by(ToolActionRequest.created_at.desc())
    if ticket_id:
        query = query.where(ToolActionRequest.ticket_id == ticket_id)
    return [action_dict(a) for a in db.scalars(query).all()]


@router.get("/{action_id}")
def get_action(action_id: str, db: Session = Depends(get_db)):
    action = db.get(ToolActionRequest, action_id)
    if action is None:
        from fastapi import HTTPException
        raise HTTPException(404, "Action not found")
    return action_dict(action)


@router.post("/{action_id}/approve")
def approve_action(
    action_id: str,
    request: ActionReviewRequest,
    db: Session = Depends(get_db),
):
    action = review_action(
        db, action_id, request.reviewer_id, "approved", request.reason
    )
    return {"message": "Action approved", **action_dict(action)}


@router.post("/{action_id}/reject")
def reject_action(
    action_id: str,
    request: ActionReviewRequest,
    db: Session = Depends(get_db),
):
    action = review_action(
        db, action_id, request.reviewer_id, "rejected", request.reason
    )
    return {"message": "Action rejected", **action_dict(action)}


@router.post("/{action_id}/execute")
def run_action(action_id: str, db: Session = Depends(get_db)):
    action = execute_action(db, action_id)
    return {
        "message": "Action execution simulation recorded. No external system was called.",
        **action_dict(action),
    }
