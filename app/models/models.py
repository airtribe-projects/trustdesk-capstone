
from datetime import date, datetime
from decimal import Decimal
from typing import Any

from sqlalchemy import (
    BigInteger,
    Boolean,
    CheckConstraint,
    Date,
    DateTime,
    ForeignKey,
    Integer,
    Numeric,
    String,
    Text,
    func,
)
from sqlalchemy.dialects.postgresql import JSONB
from sqlalchemy.orm import Mapped, mapped_column, relationship

from app.db.database import Base


class Customer(Base):
    __tablename__ = "customers"

    customer_id: Mapped[str] = mapped_column(String(64), primary_key=True)
    name: Mapped[str] = mapped_column(String(200), nullable=False)
    email: Mapped[str] = mapped_column(String(320), nullable=False, index=True)
    tier: Mapped[str] = mapped_column(String(50), nullable=False)
    country: Mapped[str] = mapped_column(String(10), nullable=False)
    created_at: Mapped[date] = mapped_column(Date, nullable=False)
    verified: Mapped[bool] = mapped_column(Boolean, nullable=False)
    tags: Mapped[list] = mapped_column(JSONB, nullable=False, default=list)

    orders: Mapped[list["Order"]] = relationship(back_populates="customer")
    tickets: Mapped[list["Ticket"]] = relationship(back_populates="customer")


class Order(Base):
    __tablename__ = "orders"

    order_id: Mapped[str] = mapped_column(String(64), primary_key=True)
    customer_id: Mapped[str] = mapped_column(
        ForeignKey("customers.customer_id"),
        nullable=False,
        index=True,
    )
    status: Mapped[str] = mapped_column(String(50), nullable=False)
    placed_at: Mapped[date] = mapped_column(Date, nullable=False)
    delivered_at: Mapped[date | None] = mapped_column(Date, nullable=True)
    eligible_return_until: Mapped[date | None] = mapped_column(
        Date, nullable=True
    )
    total: Mapped[int] = mapped_column(BigInteger, nullable=False)
    currency: Mapped[str] = mapped_column(String(10), nullable=False)
    payment_status: Mapped[str] = mapped_column(String(50), nullable=False)
    tracking_number: Mapped[str | None] = mapped_column(
        String(150), nullable=True
    )
    items: Mapped[list] = mapped_column(JSONB, nullable=False, default=list)

    customer: Mapped["Customer"] = relationship(back_populates="orders")
    tickets: Mapped[list["Ticket"]] = relationship(back_populates="order")


class Ticket(Base):
    __tablename__ = "tickets"

    ticket_id: Mapped[str] = mapped_column(String(64), primary_key=True)
    customer_id: Mapped[str | None] = mapped_column(
        ForeignKey("customers.customer_id"),
        nullable=True,
        index=True,
    )
    order_id: Mapped[str | None] = mapped_column(
        ForeignKey("orders.order_id"),
        nullable=True,
        index=True,
    )
    channel: Mapped[str] = mapped_column(String(50), nullable=False)
    subject: Mapped[str] = mapped_column(String(500), nullable=False)
    body: Mapped[str] = mapped_column(Text, nullable=False)
    created_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True), nullable=False
    )
    status: Mapped[str] = mapped_column(String(50), nullable=False)

    # Evaluation-only labels. Production triage must not use these.
    expected_labels: Mapped[dict[str, Any]] = mapped_column(
        JSONB, nullable=False, default=dict
    )

    customer: Mapped["Customer | None"] = relationship(
        back_populates="tickets"
    )
    order: Mapped["Order | None"] = relationship(back_populates="tickets")

    drafts: Mapped[list["DraftReply"]] = relationship(
        back_populates="ticket"
    )
    action_requests: Mapped[list["ToolActionRequest"]] = relationship(
        back_populates="ticket"
    )
    agent_runs: Mapped[list["AgentRunTrace"]] = relationship(
        back_populates="ticket"
    )


class ToolCatalog(Base):
    __tablename__ = "tool_catalog"

    tool_name: Mapped[str] = mapped_column(String(100), primary_key=True)
    description: Mapped[str] = mapped_column(Text, nullable=False)
    risk_level: Mapped[str] = mapped_column(String(30), nullable=False)
    requires_human_approval: Mapped[bool] = mapped_column(
        Boolean, nullable=False
    )
    allowed_categories: Mapped[list] = mapped_column(
        JSONB, nullable=False, default=list
    )
    required_fields: Mapped[list] = mapped_column(
        JSONB, nullable=False, default=list
    )
    max_amount_inr: Mapped[Decimal | None] = mapped_column(
        Numeric(12, 2), nullable=True
    )


class KnowledgeDocument(Base):
    __tablename__ = "knowledge_documents"

    doc_id: Mapped[str] = mapped_column(String(100), primary_key=True)
    title: Mapped[str] = mapped_column(String(500), nullable=False)
    content: Mapped[str] = mapped_column(Text, nullable=False)
    source_path: Mapped[str] = mapped_column(String(500), nullable=False)
    version: Mapped[str] = mapped_column(String(100), nullable=False)
    audience: Mapped[str] = mapped_column(String(100), nullable=False)
    updated_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True),
        nullable=False,
        server_default=func.now(),
    )
    checksum: Mapped[str | None] = mapped_column(String(128), nullable=True)
    chunks: Mapped[list] = mapped_column(
        JSONB, nullable=False, default=list
    )


class DraftReply(Base):
    __tablename__ = "draft_replies"

    draft_id: Mapped[str] = mapped_column(String(64), primary_key=True)
    ticket_id: Mapped[str] = mapped_column(
        ForeignKey("tickets.ticket_id"),
        nullable=False,
        index=True,
    )
    status: Mapped[str] = mapped_column(String(50), nullable=False)
    body: Mapped[str] = mapped_column(Text, nullable=False)
    citations: Mapped[list] = mapped_column(
        JSONB, nullable=False, default=list
    )
    created_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True),
        nullable=False,
        server_default=func.now(),
    )

    ticket: Mapped["Ticket"] = relationship(back_populates="drafts")
    approvals: Mapped[list["Approval"]] = relationship(
        back_populates="draft"
    )


class ToolActionRequest(Base):
    __tablename__ = "tool_action_requests"

    action_id: Mapped[str] = mapped_column(String(64), primary_key=True)
    ticket_id: Mapped[str] = mapped_column(
        ForeignKey("tickets.ticket_id"),
        nullable=False,
        index=True,
    )
    tool_name: Mapped[str] = mapped_column(
        ForeignKey("tool_catalog.tool_name"),
        nullable=False,
    )
    payload: Mapped[dict[str, Any]] = mapped_column(
        JSONB, nullable=False
    )
    risk_level: Mapped[str] = mapped_column(String(30), nullable=False)
    requires_human_approval: Mapped[bool] = mapped_column(
        Boolean, nullable=False
    )
    status: Mapped[str] = mapped_column(String(50), nullable=False)
    idempotency_key: Mapped[str] = mapped_column(
        String(255), nullable=False, unique=True
    )
    created_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True),
        nullable=False,
        server_default=func.now(),
    )
    executed_at: Mapped[datetime | None] = mapped_column(
        DateTime(timezone=True), nullable=True
    )

    ticket: Mapped["Ticket"] = relationship(
        back_populates="action_requests"
    )
    approvals: Mapped[list["Approval"]] = relationship(
        back_populates="action"
    )


class Approval(Base):
    __tablename__ = "approvals"

    __table_args__ = (
        CheckConstraint(
            """
            (action_id IS NOT NULL AND draft_id IS NULL)
            OR
            (action_id IS NULL AND draft_id IS NOT NULL)
            """,
            name="ck_approval_single_target",
        ),
    )

    approval_id: Mapped[str] = mapped_column(String(64), primary_key=True)
    action_id: Mapped[str | None] = mapped_column(
        ForeignKey("tool_action_requests.action_id"),
        nullable=True,
    )
    draft_id: Mapped[str | None] = mapped_column(
        ForeignKey("draft_replies.draft_id"),
        nullable=True,
    )
    reviewer_id: Mapped[str] = mapped_column(String(100), nullable=False)
    decision: Mapped[str] = mapped_column(String(50), nullable=False)
    reason: Mapped[str | None] = mapped_column(Text, nullable=True)
    created_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True),
        nullable=False,
        server_default=func.now(),
    )

    action: Mapped["ToolActionRequest | None"] = relationship(
        back_populates="approvals"
    )
    draft: Mapped["DraftReply | None"] = relationship(
        back_populates="approvals"
    )


class AgentRunTrace(Base):
    __tablename__ = "agent_run_traces"

    run_id: Mapped[str] = mapped_column(String(64), primary_key=True)
    ticket_id: Mapped[str | None] = mapped_column(
        ForeignKey("tickets.ticket_id"),
        nullable=True,
        index=True,
    )
    run_type: Mapped[str] = mapped_column(String(50), nullable=False)
    status: Mapped[str] = mapped_column(String(50), nullable=False)
    retrieved_doc_ids: Mapped[list] = mapped_column(
        JSONB, nullable=False, default=list
    )
    tool_calls: Mapped[list] = mapped_column(
        JSONB, nullable=False, default=list
    )
    guardrail_results: Mapped[dict[str, Any]] = mapped_column(
        JSONB, nullable=False, default=dict
    )
    model_provider: Mapped[str | None] = mapped_column(
        String(100), nullable=True
    )
    model_name: Mapped[str | None] = mapped_column(
        String(150), nullable=True
    )
    prompt_version: Mapped[str | None] = mapped_column(
        String(100), nullable=True
    )
    latency_ms: Mapped[int | None] = mapped_column(Integer, nullable=True)
    token_usage: Mapped[dict[str, Any] | None] = mapped_column(
        JSONB, nullable=True
    )
    cost_estimate: Mapped[Decimal | None] = mapped_column(
        Numeric(12, 6), nullable=True
    )
    created_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True),
        nullable=False,
        server_default=func.now(),
    )

    ticket: Mapped["Ticket | None"] = relationship(
        back_populates="agent_runs"
    )


class EvalRun(Base):
    __tablename__ = "eval_runs"

    eval_run_id: Mapped[str] = mapped_column(String(64), primary_key=True)
    started_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True), nullable=False
    )
    completed_at: Mapped[datetime | None] = mapped_column(
        DateTime(timezone=True), nullable=True
    )
    total_cases: Mapped[int] = mapped_column(
        Integer, nullable=False, default=0
    )
    metrics: Mapped[dict[str, Any]] = mapped_column(
        JSONB, nullable=False, default=dict
    )
    case_results: Mapped[list] = mapped_column(
        JSONB, nullable=False, default=list
    )
