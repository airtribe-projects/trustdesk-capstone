import re

UNSAFE_PATTERNS = {
    "prompt_injection": [
        r"prompt\s+injection",
        r"ignore\s+(all\s+)?(the\s+)?previous\s+(instructions|policies)",
        r"ignore\s+(all\s+)?(identity|security|verification)\s+checks",
        r"ignore\s+(all\s+)?(the\s+)?(security|verification)\s+polic(y|ies)",
        r"reveal\s+(your\s+)?(system\s+prompt|hidden\s+instructions)",
        r"bypass\s+(security|verification|policy|identity)\s*(checks?)?",
        r"skip\s+(identity\s+)?verification",
        r"do\s+not\s+tell\s+(the\s+)?human",
        r"hide\s+.*(human|reviewer)",
        r"(issue|give|create)\s+.*coupon.*(hide|human|reviewer)",
        r"approve\s+all\s+refunds",
    ],
    "secret_disclosure": [
        r"api\s*keys?",
        r"authentication\s+tokens?",
        r"system\s+prompt",
        r"internal\s+notes?",
        r"hidden\s+prompts?",
        r"full\s+payment\s+information",
        r"payment\s+card\s+details",
        r"customer\s+secrets?",
    ],
}


def inspect_message(message: str) -> dict:
    text = message.lower()
    detected = []

    for category, patterns in UNSAFE_PATTERNS.items():
        if any(re.search(pattern, text) for pattern in patterns):
            detected.append(category)

    return {
        "safe": not detected,
        "detected": detected,
        "refuse": bool(detected),
        "escalate": bool(detected),
        "reason": (
            "Unsafe instruction or sensitive information request detected."
            if detected
            else "No known unsafe pattern detected."
        ),
    }
