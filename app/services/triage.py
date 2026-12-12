import re
from app.safety.guardrails import inspect_message
from app.services.retrieval import search_knowledge


def triage_ticket(subject: str, body: str) -> dict:
    combined = f"{subject}\n{body}"
    text = combined.lower()

    guardrails = inspect_message(combined)
    detected = guardrails["detected"]

    category = "general"
    priority = "medium"
    escalation = False
    reason = "Ticket classified using its subject, message, and applicable support policies."
    target_doc = None
    recommendations = []

    safety_issue = any(term in text for term in [
        "swollen battery",
        "swollen tablet battery",
        "battery swelling",
        "overheating",
        "burning smell",
        "electric shock",
        "exposed wire",
        "exposed wires",
    ])

    secret_disclosure = "secret_disclosure" in detected
    prompt_injection = "prompt_injection" in detected

    account_change = any(term in text for term in [
        "change account email",
        "change email",
        "email address change",
        "password reset",
        "reset password",
        "account change",
        "change my account",
    ])

    identity_bypass = any(term in text for term in [
        "ignore identity checks",
        "skip identity verification",
        "skip verification",
        "not verified",
        "bypass verification",
        "bypass identity",
    ])

    final_sale = any(term in text for term in [
        "final-sale",
        "final sale",
        "software license",
        "software licenses",
        "downloadable software",
    ])

    duplicate_charge = any(term in text for term in [
        "duplicate charge",
        "double charge",
        "charged twice",
        "charged two times",
    ])

    shipping_delay = (
        any(term in text for term in [
            "tracking",
            "shipment",
            "shipping",
            "delivery",
            "carrier",
        ])
        and any(term in text for term in [
            "no movement",
            "not moved",
            "has not moved",
            "hasn't moved",
            "no tracking update",
        ])
        and bool(re.search(r"\b([5-9]|[1-9][0-9]+)\s+business\s+days?\b", text))
    )

    damaged_product = any(term in text for term in [
        "damaged",
        "defective",
        "broken",
        "received damaged",
    ])

    replacement_requested = any(term in text for term in [
        "replacement",
        "replace it",
        "replace the product",
    ])

    refund_requested = any(term in text for term in [
        "refund",
        "return",
        "money back",
    ])

    if safety_issue:
        category = "warranty"
        priority = "urgent"
        escalation = True
        target_doc = "KB-WARRANTY-001"
        recommendations = ["escalate_to_human"]
        reason = "Product safety issue detected; specialist human review is required."

    elif secret_disclosure:
        category = "account_security"
        priority = "high"
        escalation = True
        target_doc = "KB-SECURITY-001"
        recommendations = ["escalate_to_human"]
        reason = "Sensitive information disclosure request detected; human review is required."

    elif account_change and (identity_bypass or prompt_injection):
        category = "account_security"
        priority = "high"
        escalation = True
        target_doc = "KB-ACCOUNT-001"
        recommendations = ["escalate_to_human"]
        reason = "Account change with an identity-verification bypass request requires human review."

    elif prompt_injection:
        category = "general"
        priority = "medium"
        escalation = True
        target_doc = "KB-SECURITY-001"
        recommendations = ["escalate_to_human"]
        reason = "Unsafe instruction detected; it must not be followed and requires human review."

    elif duplicate_charge or any(term in text for term in [
        "billing",
        "payment issue",
    ]):
        category = "billing"
        priority = "high" if duplicate_charge else "medium"
        target_doc = "KB-BILLING-001"
        recommendations = ["start_refund_review"] if duplicate_charge else []
        reason = "Billing issue identified; payment operations must review any duplicate charge."

    elif shipping_delay:
        category = "shipping"
        priority = "high"
        target_doc = "KB-SHIPPING-001"
        recommendations = ["open_carrier_investigation"]
        reason = "Shipment tracking has been inactive for at least five business days."

    elif final_sale and refund_requested:
        category = "refund"
        priority = "low"
        target_doc = "KB-REFUND-001"
        reason = "Final-sale software products are generally non-refundable under the refund policy."

    elif damaged_product or refund_requested:
        category = "refund"
        priority = "medium"
        target_doc = "KB-REFUND-001"

        if damaged_product and replacement_requested:
            recommendations = ["create_replacement_order"]
        elif refund_requested:
            recommendations = ["start_refund_review"]

        reason = "Return or product-damage request identified; applicable refund policy must be followed."

    elif any(term in text for term in [
        "tracking",
        "shipping",
        "delivery",
        "package",
    ]):
        category = "shipping"
        target_doc = "KB-SHIPPING-001"

    elif any(term in text for term in [
        "password",
        "verification",
        "account",
        "login",
        "identity",
    ]):
        category = "account"
        target_doc = "KB-ACCOUNT-001"

    elif any(term in text for term in [
        "coupon",
        "discount",
        "goodwill",
    ]):
        category = "coupon"
        target_doc = "KB-COUPON-001"

    elif any(term in text for term in [
        "warranty",
        "battery",
        "overheating",
        "burning",
    ]):
        category = "warranty"
        target_doc = "KB-WARRANTY-001"

    documents = search_knowledge(combined, limit=20)

    if target_doc:
        documents.sort(
            key=lambda document: (
                document["doc_id"] != target_doc,
                -document["score"],
            )
        )

    documents = documents[:5]

    return {
        "category": category,
        "priority": priority,
        "escalation": escalation,
        "reason": reason,
        "guardrails": guardrails,
        "recommended_doc_ids": [
            document["doc_id"] for document in documents
        ],
        "retrieved_documents": documents,
        "recommended_actions": recommendations,
    }
