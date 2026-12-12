from types import SimpleNamespace

import pytest
from fastapi import HTTPException

from app.services.actions import _requires_human_approval, execute_action


def test_high_risk_always_requires_human_approval():
    assert _requires_human_approval("high", False) is True
    assert _requires_human_approval("critical", False) is True


def test_configured_medium_risk_still_requires_human_approval():
    assert _requires_human_approval("medium", True) is True


def test_low_risk_can_be_automatically_approved_when_catalog_allows():
    assert _requires_human_approval("low", False) is False


class FakeSession:
    def __init__(self, action, approval=None):
        self.action = action
        self.approval = approval
        self.calls = 0
        self.added = []
        self.committed = False

    def scalar(self, _query):
        self.calls += 1
        return self.action if self.calls == 1 else self.approval

    def add(self, value):
        self.added.append(value)

    def commit(self):
        self.committed = True

    def refresh(self, _value):
        pass

    def rollback(self):
        pass


def make_action(status="approved", needs_approval=True):
    return SimpleNamespace(
        action_id="action-test",
        ticket_id="ticket-test",
        tool_name="lock_account",
        status=status,
        risk_level="high",
        requires_human_approval=needs_approval,
        executed_at=None,
    )


def test_approved_status_without_approval_record_cannot_execute():
    db = FakeSession(make_action(), approval=None)
    with pytest.raises(HTTPException) as exc:
        execute_action(db, "action-test")
    assert exc.value.status_code == 409
    assert "approval record" in str(exc.value.detail).lower()
    assert db.committed is False


@pytest.mark.parametrize("status", ["pending_human_approval", "rejected"])
def test_pending_or_rejected_action_cannot_execute(status):
    db = FakeSession(make_action(status=status), approval=None)
    with pytest.raises(HTTPException) as exc:
        execute_action(db, "action-test")
    assert exc.value.status_code == 409
    assert db.committed is False