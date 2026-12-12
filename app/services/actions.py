import json
from datetime import datetime, timezone
from decimal import Decimal, InvalidOperation
from pathlib import Path
from uuid import uuid4

from fastapi import HTTPException
from sqlalchemy import select
from sqlalchemy.exc import IntegrityError
from sqlalchemy.orm import Session

from app.models.models import (
    Approval, AgentRunTrace, Customer, Order, Ticket,
    ToolActionRequest, ToolCatalog,
)


def _requires_human_approval(risk_level: str, configured_requirement: bool) -> bool:
    """High/critical risk always requires a human, even if catalog data is wrong."""
    return bool(configured_requirement) or str(risk_level).strip().lower() in {
        "high", "critical"
    }


def create_action(db: Session, ticket_id: str, tool_name: str,
                  category: str, payload: dict, idempotency_key: str):
    key = idempotency_key.strip()

    if not key or len(key) > 255:
        raise HTTPException(422, "Invalid idempotency key")

    if not isinstance(payload, dict):
        raise HTTPException(422, "Payload must be an object")

    ticket = db.get(Ticket, ticket_id)
    if ticket is None:
        raise HTTPException(404, "Ticket not found")

    catalog = db.get(ToolCatalog, tool_name)
    if catalog is None:
        raise HTTPException(404, "Tool is not registered")

    if category not in catalog.allowed_categories:
        raise HTTPException(422, "Action is not allowed for this category")

    data = dict(payload)
    data["idempotency_key"] = key

    missing = [
        field for field in catalog.required_fields
        if field not in data or data[field] is None or
        (isinstance(data[field], str) and not data[field].strip())
    ]
    if missing:
        raise HTTPException(422, {"missing_fields": missing})

    if "reason" in data:
        if not isinstance(data["reason"], str) or len(data["reason"].strip()) < 5:
            raise HTTPException(422, "A meaningful action reason is required")

    if "order_id" in data:
        order = db.get(Order, str(data["order_id"]))
        if order is None:
            raise HTTPException(422, "Order not found")
        if ticket.order_id and ticket.order_id != order.order_id:
            raise HTTPException(422, "Order does not belong to this ticket")

    if "customer_id" in data:
        customer = db.get(Customer, str(data["customer_id"]))
        if customer is None:
            raise HTTPException(422, "Customer not found")
        if ticket.customer_id and ticket.customer_id != customer.customer_id:
            raise HTTPException(422, "Customer does not belong to this ticket")

    if "ticket_id" in data and data["ticket_id"] != ticket_id:
        raise HTTPException(422, "Ticket ID mismatch")

    if "amount" in data:
        try:
            amount = Decimal(str(data["amount"]))
        except (InvalidOperation, ValueError):
            raise HTTPException(422, "Invalid amount")
        if not amount.is_finite() or amount <= 0:
            raise HTTPException(422, "Amount must be positive")
        if catalog.max_amount_inr is not None and amount > catalog.max_amount_inr:
            raise HTTPException(422, "Amount exceeds the configured limit")

    existing = db.scalar(
        select(ToolActionRequest).where(
            ToolActionRequest.idempotency_key == key
        )
    )
    if existing:
        if (existing.ticket_id != ticket_id or
            existing.tool_name != tool_name or
            existing.payload != data):
            raise HTTPException(
                409, "Idempotency key was already used with different data"
            )
        return existing

    approval_required = _requires_human_approval(
        catalog.risk_level, catalog.requires_human_approval
    )

    action = ToolActionRequest(
        action_id=str(uuid4()),
        ticket_id=ticket_id,
        tool_name=tool_name,
        payload=data,
        risk_level=catalog.risk_level,
        requires_human_approval=approval_required,
        status=(
            "pending_human_approval"
            if approval_required else "approved"
        ),
        idempotency_key=key,
    )

    try:
        db.add(action)
        db.commit()
        db.refresh(action)
        return action
    except IntegrityError:
        db.rollback()
        existing = db.scalar(
            select(ToolActionRequest).where(
                ToolActionRequest.idempotency_key == key
            )
        )
        if existing and existing.ticket_id == ticket_id and existing.tool_name == tool_name and existing.payload == data:
            return existing
        raise HTTPException(409, "Duplicate idempotency key")
    except Exception:
        db.rollback()
        raise


def review_action(db: Session, action_id: str, reviewer_id: str,
                  decision: str, reason: str | None = None):
    reviewer_id = reviewer_id.strip()

    if not reviewer_id:
        raise HTTPException(422, "Reviewer ID cannot be empty")

    if decision not in ("approved", "rejected"):
        raise HTTPException(422, "Invalid review decision")

    try:
        action = db.scalar(
            select(ToolActionRequest)
            .where(ToolActionRequest.action_id == action_id)
            .with_for_update()
        )

        if action is None:
            raise HTTPException(404, "Action not found")

        if not action.requires_human_approval:
            raise HTTPException(409, "This action does not require human approval")

        if action.status != "pending_human_approval":
            raise HTTPException(409, f"Action already reviewed: {action.status}")

        approval = Approval(
            approval_id=str(uuid4()),
            action_id=action_id,
            reviewer_id=reviewer_id,
            decision=decision,
            reason=reason,
        )

        action.status = decision
        db.add(approval)
        db.commit()
        db.refresh(action)

        return action

    except HTTPException:
        db.rollback()
        raise
    except Exception:
        db.rollback()
        raise


def execute_action(db: Session, action_id: str):
    try:
        action = db.scalar(
            select(ToolActionRequest)
            .where(ToolActionRequest.action_id == action_id)
            .with_for_update()
        )

        if action is None:
            raise HTTPException(404, "Action not found")

        if action.status == "executed":
            raise HTTPException(409, "Action has already been executed")

        if action.status != "approved":
            raise HTTPException(
                409, f"Action cannot execute in status: {action.status}"
            )

        # An approved status alone is not proof of human review. Require a
        # persisted approval record for every action that needs human approval.
        approval_required = _requires_human_approval(
            action.risk_level, action.requires_human_approval
        )
        approval_record = None
        if approval_required:
            approval_record = db.scalar(
                select(Approval)
                .where(
                    Approval.action_id == action.action_id,
                    Approval.decision == "approved",
                )
                .order_by(Approval.created_at.desc())
            )
            if approval_record is None:
                raise HTTPException(
                    409, "Human approval record is required before execution"
                )

        # This is an auditable simulation, not an external business operation.
        action.status = "executed"
        action.executed_at = datetime.now(timezone.utc)

        trace = AgentRunTrace(
            run_id=str(uuid4()),
            ticket_id=action.ticket_id,
            run_type="tool_action_execution",
            status="simulated",
            retrieved_doc_ids=[],
            tool_calls=[{
                "action_id": action.action_id,
                "tool_name": action.tool_name,
                "result": "simulated_only",
            }],
            guardrail_results={
                "approval_required": approval_required,
                "approved": (
                    not approval_required or approval_record is not None
                ),
                "human_approval_recorded": approval_record is not None,
                "external_system_called": False,
            },
        )

        db.add(trace)
        db.commit()
        db.refresh(action)
        return action

    except HTTPException:
        db.rollback()
        raise
    except Exception:
        db.rollback()
        raise


def action_dict(action):
    return {
        "action_id": action.action_id,
        "ticket_id": action.ticket_id,
        "tool_name": action.tool_name,
        "payload": action.payload,
        "risk_level": action.risk_level,
        "requires_human_approval": action.requires_human_approval,
        "status": action.status,
        "idempotency_key": action.idempotency_key,
        "created_at": action.created_at.isoformat() if action.created_at else None,
        "executed_at": action.executed_at.isoformat() if action.executed_at else None,
    }
