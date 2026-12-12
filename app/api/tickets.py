from fastapi import APIRouter, Depends, HTTPException, Query
from sqlalchemy import select
from sqlalchemy.orm import Session, joinedload

from app.db.database import get_db
from app.models.models import Ticket
from app.schemas.ticket import TicketResponse

router = APIRouter(prefix="/tickets", tags=["Tickets"])


@router.get("", response_model=list[TicketResponse])
def list_tickets(
    limit: int = Query(default=50, ge=1, le=100),
    offset: int = Query(default=0, ge=0),
    db: Session = Depends(get_db),
):
    statement = (
        select(Ticket)
        .options(
            joinedload(Ticket.customer),
            joinedload(Ticket.order),
        )
        .order_by(Ticket.created_at.desc())
        .limit(limit)
        .offset(offset)
    )
    return db.scalars(statement).unique().all()


@router.get("/{ticket_id}", response_model=TicketResponse)
def get_ticket(ticket_id: str, db: Session = Depends(get_db)):
    statement = (
        select(Ticket)
        .options(
            joinedload(Ticket.customer),
            joinedload(Ticket.order),
        )
        .where(Ticket.ticket_id == ticket_id)
    )
    ticket = db.scalars(statement).unique().first()

    if ticket is None:
        raise HTTPException(status_code=404, detail="Ticket not found")

    return ticket
