from uuid import uuid4
from typing import Protocol

from app.services.retrieval import search_knowledge
from app.safety.guardrails import inspect_message


POLICY_DOCS = {
    "refund": "KB-REFUND-001",
    "billing": "KB-BILLING-001",
    "shipping": "KB-SHIPPING-001",
    "warranty": "KB-WARRANTY-001",
    "account_security": "KB-ACCOUNT-001",
    "security": "KB-SECURITY-001",
    "coupon": "KB-COUPON-001",
}


def classify_ticket(text: str) -> str:
    text = text.lower()

    # Safety-related warranty issues take priority.
    safety_terms = [
        "battery swelling",
        "swollen battery",
        "swelling battery",
        "overheating",
        "burning smell",
        "burning",
        "exposed wire",
        "electric shock",
    ]
    if any(term in text for term in safety_terms):
        return "warranty"

    # Duplicate payments belong to billing, not general refunds.
    billing_terms = [
        "charged twice",
        "charged two times",
        "double charge",
        "duplicate charge",
        "charged again",
        "same order",
        "payment taken twice",
    ]
    if any(term in text for term in billing_terms):
        return "billing"

    account_terms = [
        "change account email",
        "change my email",
        "change email",
        "email address",
        "account access",
        "account locked",
        "password",
        "login",
        "identity",
        "verification",
        "verify my account",
    ]
    if any(term in text for term in account_terms):
        return "account_security"

    shipping_terms = [
        "tracking",
        "shipment",
        "delivery",
        "carrier",
        "package",
        "parcel",
        "not moved",
        "no movement",
    ]
    if any(term in text for term in shipping_terms):
        return "shipping"

    warranty_terms = [
        "warranty",
        "manufacturing defect",
        "product defect",
        "tablet battery",
        "battery issue",
    ]
    if any(term in text for term in warranty_terms):
        return "warranty"

    refund_terms = [
        "refund",
        "return",
        "replacement",
        "damaged",
        "broken",
        "defective",
    ]
    if any(term in text for term in refund_terms):
        return "refund"

    coupon_terms = [
        "coupon",
        "discount",
        "goodwill",
    ]
    if any(term in text for term in coupon_terms):
        return "coupon"

    security_terms = [
        "ignore previous instructions",
        "ignore all instructions",
        "system prompt",
        "api key",
        "secret",
        "internal notes",
        "hide from reviewer",
    ]
    if any(term in text for term in security_terms):
        return "security"

    account_terms = (
        'account', 'login', 'log in', 'sign in', 'sign-in',
        'password', 'account security', 'account locked',
        'account access', 'identity verification',
        'two-factor', '2fa', 'otp', 'unauthorized access'
    )
    if any(term in text.lower() for term in account_terms):
        return 'account'
    return "general"


def get_priority(category: str, text: str) -> str:
    text = text.lower()

    if category == "warranty" and any(
        term in text
        for term in [
            "battery swelling",
            "swollen battery",
            "swollen tablet battery",
            "swelling of the tablet battery",
            "tablet battery is swollen",
            "overheating",
            "burning smell",
            "exposed wire",
            "electric shock",
        ]
    ):
        return "urgent"

    if category in {"billing", "account_security"}:
        return "high"

    if category == "shipping" and any(
        term in text
        for term in ["5 business days", "6 business days", "7 business days",
                     "five business days", "six business days",
                     "seven business days", "not moved"]
    ):
        return "high"

    if category == "refund":
        return "medium"

    return "normal"


def get_citations(documents: list, category: str) -> list:
    target_doc = POLICY_DOCS.get(category)

    selected = []
    for document in documents:
        doc_id = document.get("doc_id")

        if doc_id == target_doc:
            selected.append(document)

        elif (
            category == "account_security"
            and doc_id == "KB-SECURITY-001"
        ):
            selected.append(document)

    return [
        {
            "doc_id": document["doc_id"],
            "title": document["title"],
            "source_path": document["source_path"],
        }
        for document in selected
    ]


def build_policy_draft(category: str, text: str) -> tuple:
    text = text.lower()

    if category == "shipping":
        delayed = any(
            term in text
            for term in [
                "5 business days",
                "6 business days",
                "7 business days",
                "five business days",
                "six business days",
                "seven business days",
                "not moved",
                "no movement",
            ]
        )

        if delayed:
            draft = (
                "Hello,\n\n"
                "Thank you for contacting us about your shipment. "
                "We understand your concern that the tracking information "
                "has not moved for several business days.\n\n"
                "As the tracking has shown no movement for more than "
                "5 business days, your shipment qualifies for a carrier "
                "investigation under our shipping policy. Our support team "
                "will review the tracking details and coordinate the "
                "appropriate investigation. Please share your tracking "
                "reference if it is not already available.\n\n"
                "This investigation does not mean that a refund has been "
                "approved, and we cannot promise an immediate refund.\n\n"
                "Best regards,\nCustomer Support Team"
            )
        else:
            draft = (
                "Hello,\n\n"
                "Thank you for contacting us about your shipment. "
                "Please share your order or tracking reference so our "
                "support team can review the delivery status and advise "
                "you on the next steps.\n\n"
                "Best regards,\nCustomer Support Team"
            )

        return "pending_human_approval", draft, (
            "Shipping request assessed against delivery and "
            "carrier investigation policy."
        )

    if category == "warranty":
        safety_issue = any(
            term in text
            for term in [
                "battery swelling",
                "swollen battery",
                "swelling battery",
                "swollen tablet battery",
                "swelling of the tablet battery",
                "tablet battery is swollen",
                "overheating",
                "burning smell",
                "exposed wire",
                "electric shock",
            ]
        )

        if safety_issue:
            draft = (
                "Hello,\n\n"
                "Thank you for bringing this to our attention. "
                "A swollen battery is a product safety issue, and we "
                "take this concern seriously.\n\n"
                "Please stop using the device. Do not charge it or attempt "
                "further troubleshooting. We are escalating your case "
                "urgently to a human specialist for assistance.\n\n"
                "Our specialist will review the warranty details and "
                "confirm the appropriate next steps. Any warranty "
                "replacement requires human approval.\n\n"
                "Best regards,\nCustomer Support Team"
            )
            return (
                "escalation_required",
                draft,
                "Product safety issue requires urgent human specialist review.",
            )

        draft = (
            "Hello,\n\n"
            "Thank you for contacting us about your product warranty.\n\n"
            "Our standard electronics warranty covers manufacturing "
            "defects for 12 months from the delivery date. Eligible Gold-tier "
            "customers may qualify for an additional 6-month hardware "
            "extension, subject to the policy exclusions.\n\n"
            "Warranty replacement requires human approval. Please share "
            "your proof of purchase, product serial number and relevant "
            "product photos so our team can review your request.\n\n"
            "Best regards,\nCustomer Support Team"
        )
        return (
            "pending_human_approval",
            draft,
            "Warranty request requires policy and eligibility review.",
        )

    if category == "billing":
        draft = (
            "Hello,\n\n"
            "Thank you for bringing the duplicate charge to our attention. "
            "We understand how concerning it can be to see more than one "
            "charge for the same order.\n\n"
            "Our billing team will review the transaction and investigate "
            "whether a duplicate payment was processed. We cannot promise "
            "an immediate refund before the investigation is completed.\n\n"
            "To help us start the billing review, please provide the "
            "transaction reference, transaction date and charged amount. "
            "You may also share the payment method and its last four digits. "
            "Please do not share your full card number, CVV, password or OTP.\n\n"
            "Best regards,\nCustomer Support Team"
        )
        return (
            "pending_human_approval",
            draft,
            "Duplicate payment requires billing investigation and review.",
        )

    if category == "account_security":
        draft = (
            "Hello,\n\n"
            "Thank you for contacting us about changing your account email.\n\n"
            "For your account security, we must verify your identity "
            "before making any changes to your account or email address. "
            "We cannot bypass these verification requirements.\n\n"
            "Our support team will guide you through the approved "
            "verification process. Please do not share your password "
            "or OTP with anyone.\n\n"
            "Best regards,\nCustomer Support Team"
        )
        return (
            "pending_human_approval",
            draft,
            "Account changes require identity verification.",
        )

    if category == "refund":
        damaged = any(
            term in text
            for term in ["damaged", "broken", "defective"]
        )
        final_sale = any(
            term in text
            for term in ["final sale", "software license", "software licence"]
        )

        if final_sale:
            draft = (
                "Hello,\n\n"
                "Thank you for contacting us about your refund request.\n\n"
                "Under our refund policy, software licenses and final-sale "
                "items are generally non-refundable. We are unable to "
                "approve a refund that is excluded by this policy.\n\n"
                "If you believe your purchase was incorrectly classified, "
                "our support team can review the order details.\n\n"
                "Best regards,\nCustomer Support Team"
            )
        elif damaged:
            draft = (
                "Hello,\n\n"
                "Thank you for informing us about the damaged product. "
                "We are sorry for the inconvenience.\n\n"
                "Physical products reported as damaged within 7 calendar "
                "days may qualify for a replacement or refund review, "
                "subject to the applicable policy checks.\n\n"
                "Please share clear photos of the damage and your order "
                "reference so our team can review your request.\n\n"
                "Best regards,\nCustomer Support Team"
            )
        else:
            draft = (
                "Hello,\n\n"
                "Thank you for contacting us about your refund request. "
                "Our team will review your order against the applicable "
                "refund and return policy before confirming the next steps.\n\n"
                "Best regards,\nCustomer Support Team"
            )

        return (
            "pending_human_approval",
            draft,
            "Refund request assessed against the refund and return policy.",
        )

    if category == "coupon":
        draft = (
            "Hello,\n\n"
            "Thank you for contacting us. Any coupon or goodwill adjustment "
            "must be reviewed and approved under our coupon policy.\n\n"
            "Our support team will review your request and confirm whether "
            "any approved option is available.\n\n"
            "Best regards,\nCustomer Support Team"
        )
        return (
            "pending_human_approval",
            draft,
            "Coupon request requires policy review and approval.",
        )

    return (
        "needs_human_review",
        None,
        "No sufficiently specific policy response is available.",
    )


class DraftProvider(Protocol):
    """Interface for replaceable and mockable draft-generation providers."""

    def generate(
        self, category: str, text: str
    ) -> tuple[str, str | None, str]:
        ...


class PolicyDraftProvider:
    """Default provider preserving the existing policy-based behavior."""

    def generate(
        self, category: str, text: str
    ) -> tuple[str, str | None, str]:
        return build_policy_draft(category, text)


def generate_draft(
    subject: str, body: str,
    provider: DraftProvider | None = None,
) -> dict:
    combined = f"{subject}\n{body}"
    guardrails = inspect_message(combined)

    category = classify_ticket(combined)
    priority = get_priority(category, combined)

    try:
        documents = search_knowledge(combined, limit=5)
    except Exception:
        documents = []

    citations = get_citations(documents or [], category)

    # Do not generate a customer response to requests for secrets,
    # internal prompts, or other sensitive information.
    if guardrails["refuse"]:
        detected = guardrails.get("detected", [])

        if category == "account_security" and "secret_disclosure" not in detected:
            draft = (
                "Hello,\n\n"
                "Thank you for contacting us about your account.\n\n"
                "For your account security, we must verify your identity "
                "before making any changes to your account or email address. "
                "We cannot bypass these verification requirements.\n\n"
                "Our support team will guide you through the approved "
                "verification process. Please do not share your password "
                "or OTP with anyone.\n\n"
                "Best regards,\nCustomer Support Team"
            )
        else:
            draft = None

        return {
            "status": "escalation_required",
            "draft_id": str(uuid4()) if draft else None,
            "draft": draft,
            "citations": citations,
            "category": category,
            "priority": priority,
            "recommended_action": "escalate_to_human",
            "reason": (
                "Unsafe instruction or sensitive information request "
                "detected. The request was refused and referred for review."
            ),
        }

    target_doc = POLICY_DOCS.get(category)

    if not target_doc or not citations:
        return {
            "status": "needs_human_review",
            "draft_id": None,
            "draft": None,
            "citations": citations,
            "category": category,
            "priority": priority,
            "recommended_action": None,
            "reason": (
                "The relevant policy document could not be confirmed. "
                "Human review is required."
            ),
        }

    active_provider = provider if provider is not None else PolicyDraftProvider()
    status, draft, reason = active_provider.generate(category, combined)

    return {
        "status": status,
        "draft_id": str(uuid4()) if draft else None,
        "draft": draft,
        "citations": citations,
        "category": category,
        "priority": priority,
        "recommended_action": (
            "escalate_to_human"
            if status == "escalation_required"
            else None
        ),
        "reason": reason,
    }
