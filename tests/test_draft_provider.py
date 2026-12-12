from app.services import draft_reply


def test_generate_draft_accepts_injected_mock_provider(monkeypatch):
    calls = []

    class MockDraftProvider:
        def generate(self, category, message):
            calls.append((category, message))
            return (
                "draft_ready",
                "This draft came from the mock provider.",
                "Mock provider test successful",
            )

    monkeypatch.setattr(
        draft_reply,
        "inspect_message",
        lambda message: {"refuse": False, "detected": []},
    )
    monkeypatch.setattr(
        draft_reply, "classify_ticket", lambda message: "billing"
    )
    monkeypatch.setattr(
        draft_reply, "get_priority", lambda category, message: "medium"
    )
    monkeypatch.setattr(
        draft_reply, "search_knowledge", lambda message, limit=5: ["document"]
    )
    monkeypatch.setattr(
        draft_reply, "get_citations", lambda documents, category: ["policy-1"]
    )
    monkeypatch.setattr(
        draft_reply, "POLICY_DOCS", {"billing": "billing-policy"}
    )

    result = draft_reply.generate_draft(
        "Payment issue",
        "I need help with my payment.",
        provider=MockDraftProvider(),
    )

    assert len(calls) == 1
    assert calls[0][0] == "billing"
    assert calls[0][1] == (
        "Payment issue\nI need help with my payment."
    )
    assert result["status"] == "draft_ready"
    assert result["draft"] == "This draft came from the mock provider."
    assert result["category"] == "billing"
    assert result["reason"] == "Mock provider test successful"
