from pydantic import BaseModel, Field
from typing import Any

class LoginRequest(BaseModel):
    username: str
    password: str

class ActionRequest(BaseModel):
    ticket_id: str
    tool_name: str
    payload: dict[str, Any] = Field(default_factory=dict)
    idempotency_key: str

class DecisionRequest(BaseModel):
    decision: str
    reason: str = ""

class EvalRequest(BaseModel):
    pass
