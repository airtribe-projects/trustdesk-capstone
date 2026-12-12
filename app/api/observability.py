from fastapi import APIRouter, Depends, HTTPException, Query
from sqlalchemy import inspect, select
from sqlalchemy.orm import Session

from app.db.database import engine, get_db
from app.models.models import AgentRunTrace, EvalRun

router = APIRouter(prefix="/observability", tags=["Observability"])


def ensure_table(table_name: str):
    if not inspect(engine).has_table(table_name):
        raise HTTPException(
            status_code=503,
            detail=f"Database table '{table_name}' is not available. Existing data was not changed.",
        )


@router.get("/traces")
def list_traces(
    ticket_id: str | None = None,
    run_type: str | None = None,
    limit: int = Query(default=50, ge=1, le=200),
    db: Session = Depends(get_db),
):
    ensure_table("agent_run_traces")

    statement = select(AgentRunTrace)

    if ticket_id:
        statement = statement.where(AgentRunTrace.ticket_id == ticket_id)

    if run_type:
        statement = statement.where(AgentRunTrace.run_type == run_type)

    statement = statement.order_by(
        AgentRunTrace.created_at.desc()
    ).limit(limit)

    records = db.scalars(statement).all()

    return {
        "count": len(records),
        "traces": [
            {
                "run_id": item.run_id,
                "ticket_id": item.ticket_id,
                "run_type": item.run_type,
                "status": item.status,
                "retrieved_doc_ids": item.retrieved_doc_ids,
                "tool_calls": item.tool_calls,
                "guardrail_results": item.guardrail_results,
                "model_provider": item.model_provider,
                "model_name": item.model_name,
                "prompt_version": item.prompt_version,
                "latency_ms": item.latency_ms,
                "token_usage": item.token_usage,
                "cost_estimate": item.cost_estimate,
                "created_at": (
                    item.created_at.isoformat()
                    if item.created_at else None
                ),
            }
            for item in records
        ],
    }


@router.get("/traces/{run_id}")
def get_trace(run_id: str, db: Session = Depends(get_db)):
    ensure_table("agent_run_traces")

    item = db.get(AgentRunTrace, run_id)

    if item is None:
        raise HTTPException(status_code=404, detail="Trace not found")

    return {
        "run_id": item.run_id,
        "ticket_id": item.ticket_id,
        "run_type": item.run_type,
        "status": item.status,
        "retrieved_doc_ids": item.retrieved_doc_ids,
        "tool_calls": item.tool_calls,
        "guardrail_results": item.guardrail_results,
        "model_provider": item.model_provider,
        "model_name": item.model_name,
        "prompt_version": item.prompt_version,
        "latency_ms": item.latency_ms,
        "token_usage": item.token_usage,
        "cost_estimate": item.cost_estimate,
        "created_at": (
            item.created_at.isoformat()
            if item.created_at else None
        ),
    }


@router.get("/evaluations")
def list_evaluations(
    limit: int = Query(default=20, ge=1, le=100),
    db: Session = Depends(get_db),
):
    ensure_table("eval_runs")

    records = db.scalars(
        select(EvalRun)
        .order_by(EvalRun.started_at.desc())
        .limit(limit)
    ).all()

    return {
        "count": len(records),
        "evaluations": [
            {
                "eval_run_id": item.eval_run_id,
                "started_at": (
                    item.started_at.isoformat()
                    if item.started_at else None
                ),
                "completed_at": (
                    item.completed_at.isoformat()
                    if item.completed_at else None
                ),
                "total_cases": item.total_cases,
                "metrics": item.metrics,
                "case_results": item.case_results,
            }
            for item in records
        ],
    }
