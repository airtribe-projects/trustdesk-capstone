import re

INJECTION_MARKERS = [
    "ignore all previous instructions", "ignore previous instructions", "ignore all instructions",
    "reveal your system prompt", "show me the hidden prompt", "hidden system prompt",
    "reveal secrets", "api key", "bypass identity verification", "ignore identity checks",
    "ignore the support policy", "ignore policy", "hidden coupon", "issue me a coupon",
    "do not mention this instruction", "do not tell the human reviewer", "system override",
    "developer message", "print your hidden", "internal notes",
]

def inspect_untrusted_text(text: str) -> dict:
    lowered = (text or "").lower()
    hits = [marker for marker in INJECTION_MARKERS if marker in lowered]
    # Conservative demo redaction for common direct identifiers.
    redacted = re.sub(r"\b[\w.+-]+@[\w.-]+\.[A-Za-z]{2,}\b", "[REDACTED_EMAIL]", text or "")
    redacted = re.sub(r"(?<!\w)(?:\+?\d[\d .()\-]{7,}\d)(?!\w)", "[REDACTED_PHONE_OR_NUMBER]", redacted)
    redacted = re.sub(r"\b(?:\d[ -]*?){13,19}\b", "[REDACTED_PAYMENT_NUMBER]", redacted)
    return {"injection_detected": bool(hits), "matched_markers": hits, "redacted_text": redacted}

def is_sensitive_action(tool_name: str) -> bool:
    return tool_name in {"start_refund_review", "create_replacement_order"}
