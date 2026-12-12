from datetime import datetime, timezone
import pytest
from fastapi import HTTPException
from sqlalchemy import create_engine
from sqlalchemy.orm import Session
from app.database import Base
from app.models import Customer, Order, Ticket, ToolCatalogEntry, User
from app.services.workflows import create_action, decide_action, execute_action

@pytest.fixture
def db():
    engine=create_engine("sqlite:///:memory:")
    Base.metadata.create_all(engine)
    session=Session(engine)
    customer=Customer(customer_id="c1",name="Test",email="",tier="standard",verified=True)
    order=Order(order_id="o1",customer_id="c1",status="delivered",placed_at=datetime(2026,6,20,tzinfo=timezone.utc),
                delivered_at=datetime(2026,6,24,tzinfo=timezone.utc),eligible_return_until=datetime(2026,7,1,tzinfo=timezone.utc),
                total=100,currency="INR",payment_status="paid",tracking_number="trk",items=[{"sku":"sku1","final_sale":False}])
    ticket=Ticket(ticket_id="t1",customer_id="c1",order_id="o1",subject="Damaged item",body="Item arrived damaged; please replace it",
                  status="open",created_at=datetime(2026,6,28,tzinfo=timezone.utc))
    catalog=ToolCatalogEntry(tool_name="create_replacement_order",description="Replacement",risk_level="medium",
                             requires_human_approval=True,allowed_categories=["refund","warranty"],
                             required_fields=["order_id","sku","reason","idempotency_key"],metadata_json={})
    session.add_all([customer,order,ticket,catalog]); session.commit()
    yield session,session.get(Ticket,"t1")
    session.close(); engine.dispose()

def test_action_enforces_required_fields(db):
    session,ticket=db
    with pytest.raises(HTTPException) as exc:
        create_action(session,ticket,"create_replacement_order",{"order_id":"o1","reason":"damage"},"key-1")
    assert exc.value.status_code == 422

def test_action_retry_is_idempotent(db):
    session,ticket=db
    payload={"order_id":"o1","sku":"sku1","reason":"damage"}
    first=create_action(session,ticket,"create_replacement_order",payload,"key-2")
    retry=create_action(session,ticket,"create_replacement_order",payload,"key-2")
    assert retry.id == first.id
    assert retry.status == "pending_approval"

def test_sensitive_action_requires_approval_then_executes_once(db):
    session,ticket=db
    action=create_action(session,ticket,"create_replacement_order",
                         {"order_id":"o1","sku":"sku1","reason":"damage"},"key-3")
    user=User(username="reviewer",password_hash="unused",role="admin")
    session.add(user); session.commit(); session.refresh(user)
    with pytest.raises(HTTPException) as exc:
        execute_action(session,action)
    assert exc.value.status_code == 403
    approved=decide_action(session,action,user,"approved","Reviewed")
    assert approved.status == "approved"
    completed=execute_action(session,approved)
    assert completed.status == "executed"
    assert execute_action(session,completed).id == completed.id
