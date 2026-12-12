import pytest
from fastapi import HTTPException
from app.services.workflows import execute_action

class FakeQuery:
    def __init__(self, model, action): self.model=model; self.action=action
    def filter_by(self, **kwargs): return self
    def with_for_update(self): return self
    def first(self): return self.action if self.model.__name__ == "ToolAction" else None
class FakeDB:
    def __init__(self, action): self.action=action
    def query(self, model): return FakeQuery(model,self.action)

class FakeAction:
    id="action-1"
    status="pending_approval"

def test_execution_without_approval_is_blocked():
    action=FakeAction()
    with pytest.raises(HTTPException) as exc:
        execute_action(FakeDB(action),action)
    assert exc.value.status_code == 403
