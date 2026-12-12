from types import SimpleNamespace

import pytest
from fastapi import HTTPException

import app.services.actions as actions


class FakeQuery:
    def __init__(self, model):
        self.model = model

    def where(self, *args):
        return self

    def with_for_update(self):
        return self

    def order_by(self, *args):
        return self


class FakeColumn:
    def __eq__(self, other):
        return self

    def desc(self):
        return self


class FakeApproval:
    action_id = FakeColumn()
    decision = FakeColumn()
    created_at = FakeColumn()

    def __init__(self, **kwargs):
        self.__dict__.update(kwargs)


class FakeTrace:
    def __init__(self, **kwargs):
        self.__dict__.update(kwargs)


def make_fake_action(**kwargs):
    defaults = {
        "action_id": "action-test",
        "ticket_id": "TKT-TEST",
        "tool_name": "escalate_to_human",
        "payload": {},
        "risk_level": "low",
        "requires_human_approval": False,
        "status": "approved",
        "idempotency_key": "key-test",
        "created_at": None,
        "executed_at": None,
    }
    defaults.update(kwargs)
    return SimpleNamespace(**defaults)


class FakeSession:
    def __init__(self, gets=None, scalars=None):
        self.gets = gets or {}
        self.scalars = scalars or {}
        self.added = []
        self.committed = False
        self.rolled_back = False

    def get(self, model, key):
        return self.gets.get((model, key))

    def scalar(self, query):
        return self.scalars.get(query.model)

    def add(self, value):
        self.added.append(value)

    def commit(self):
        self.committed = True

    def refresh(self, value):
        pass

    def rollback(self):
        self.rolled_back = True


@pytest.fixture
def isolated_actions(monkeypatch):
    class FakeTicket:
        pass

    class FakeCatalog:
        pass

    class FakeOrder:
        pass

    class FakeCustomer:
        pass

    class FakeToolActionRequest:
        action_id = FakeColumn()
        idempotency_key = FakeColumn()

        def __init__(self, **kwargs):
            self.__dict__.update(kwargs)

    monkeypatch.setattr(actions, "Ticket", FakeTicket)
    monkeypatch.setattr(actions, "ToolCatalog", FakeCatalog)
    monkeypatch.setattr(actions, "Order", FakeOrder)
    monkeypatch.setattr(actions, "Customer", FakeCustomer)
    monkeypatch.setattr(actions, "ToolActionRequest", FakeToolActionRequest)
    monkeypatch.setattr(actions, "Approval", FakeApproval)
    monkeypatch.setattr(actions, "AgentRunTrace", FakeTrace)
    monkeypatch.setattr(actions, "select", lambda model: FakeQuery(model))

    return SimpleNamespace(
        Ticket=FakeTicket,
        Catalog=FakeCatalog,
        Action=FakeToolActionRequest,
        Approval=FakeApproval,
    )


def make_creation_session(types, existing=None):
    ticket = SimpleNamespace(
        ticket_id="TKT-TEST",
        customer_id=None,
        order_id=None,
    )

    catalog = SimpleNamespace(
        risk_level="low",
        requires_human_approval=False,
        allowed_categories=["general"],
        required_fields=[
            "ticket_id", "reason", "queue", "idempotency_key"
        ],
        max_amount_inr=None,
    )

    return FakeSession(
        gets={
            (types.Ticket, "TKT-TEST"): ticket,
            (types.Catalog, "escalate_to_human"): catalog,
        },
        scalars={types.Action: existing},
    )


def test_create_action_success(isolated_actions):
    db = make_creation_session(isolated_actions)

    result = actions.create_action(
        db,
        "TKT-TEST",
        "escalate_to_human",
        "general",
        {
            "ticket_id": "TKT-TEST",
            "reason": "Customer needs assistance",
            "queue": "support",
        },
        "key-create-1",
    )

    assert result.tool_name == "escalate_to_human"
    assert result.status == "approved"
    assert result.idempotency_key == "key-create-1"
    assert db.committed is True
    assert len(db.added) == 1


def test_duplicate_idempotency_returns_existing_action(isolated_actions):
    existing = make_fake_action(
        payload={
            "ticket_id": "TKT-TEST",
            "reason": "Customer needs assistance",
            "queue": "support",
            "idempotency_key": "key-duplicate",
        },
        idempotency_key="key-duplicate",
    )

    db = make_creation_session(isolated_actions, existing)

    result = actions.create_action(
        db,
        "TKT-TEST",
        "escalate_to_human",
        "general",
        {
            "ticket_id": "TKT-TEST",
            "reason": "Customer needs assistance",
            "queue": "support",
        },
        "key-duplicate",
    )

    assert result is existing
    assert db.committed is False
    assert db.added == []


def test_conflicting_idempotency_key_returns_409(isolated_actions):
    existing = make_fake_action(
        payload={"different": "payload"},
        idempotency_key="key-conflict",
    )

    db = make_creation_session(isolated_actions, existing)

    with pytest.raises(HTTPException) as exc:
        actions.create_action(
            db,
            "TKT-TEST",
            "escalate_to_human",
            "general",
            {
                "ticket_id": "TKT-TEST",
                "reason": "Customer needs assistance",
                "queue": "support",
            },
            "key-conflict",
        )

    assert exc.value.status_code == 409


@pytest.mark.parametrize("decision", ["approved", "rejected"])
def test_human_review_records_decision(isolated_actions, decision):
    action = make_fake_action(
        status="pending_human_approval",
        requires_human_approval=True,
        risk_level="medium",
    )

    db = FakeSession(scalars={isolated_actions.Action: action})

    result = actions.review_action(
        db,
        "action-test",
        "reviewer-test",
        decision,
        "Reviewed in isolated test",
    )

    assert result.status == decision
    assert db.committed is True
    assert len(db.added) == 1
    assert db.added[0].reviewer_id == "reviewer-test"
    assert db.added[0].decision == decision


def test_approved_action_executes_as_simulation(isolated_actions):
    action = make_fake_action(
        status="approved",
        risk_level="medium",
        requires_human_approval=True,
    )

    approval = SimpleNamespace(decision="approved")

    db = FakeSession(
        scalars={
            isolated_actions.Action: action,
            isolated_actions.Approval: approval,
        }
    )

    result = actions.execute_action(db, "action-test")

    assert result.status == "executed"
    assert result.executed_at is not None
    assert db.committed is True

    traces = [
        item for item in db.added
        if isinstance(item, FakeTrace)
    ]

    assert len(traces) == 1

    trace = traces[0]
    assert trace.status == "simulated"
    assert trace.run_type == "tool_action_execution"
    assert trace.guardrail_results["external_system_called"] is False
    assert trace.guardrail_results["human_approval_recorded"] is True


def test_repeated_execution_is_rejected(isolated_actions):
    action = make_fake_action(status="executed")

    db = FakeSession(
        scalars={isolated_actions.Action: action}
    )

    with pytest.raises(HTTPException) as exc:
        actions.execute_action(db, "action-test")

    assert exc.value.status_code == 409
    assert db.rolled_back is True
    assert db.added == []
