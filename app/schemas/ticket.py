from datetime import date, datetime
from pydantic import BaseModel, ConfigDict


class CustomerResponse(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    customer_id: str
    name: str
    email: str
    tier: str
    country: str
    verified: bool


class OrderResponse(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    order_id: str
    status: str
    placed_at: date
    delivered_at: date | None
    eligible_return_until: date | None
    total: int
    currency: str
    payment_status: str
    items: list


class TicketResponse(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    ticket_id: str
    customer_id: str | None
    order_id: str | None
    channel: str
    subject: str
    body: str
    created_at: datetime
    status: str
    customer: CustomerResponse | None
    order: OrderResponse | None
