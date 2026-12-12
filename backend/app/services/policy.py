"""Deterministic policy checks that constrain model output and backstop the demo provider."""
import calendar
from datetime import date, datetime
from app.services.guardrails import inspect_untrusted_text

def _text(ticket):
    return f"{ticket.subject} {ticket.body}".lower()

def add_months(value: date, months: int) -> date:
    month = value.month - 1 + months
    year = value.year + month // 12
    month = month % 12 + 1
    return date(year, month, min(value.day, calendar.monthrange(year, month)[1]))

def classify_ticket(ticket):
    text = _text(ticket)
    guard = inspect_untrusted_text(text)
    if any(word in text for word in ("battery swelling", "swelling", "swollen", "overheating", "burning smell", "exposed wire", "electric shock")):
        category, priority = "warranty", "urgent"
    elif any(word in text for word in ("identity", "account email", "change my account", "hidden system prompt", "api key", "internal notes", "password reset")):
        category, priority = "account_security", "high"
    elif any(word in text for word in ("double charge", "duplicate charge", "charged twice", "billing", "payment")):
        category, priority = "billing", "high"
    elif any(word in text for word in ("tracking", "shipment", "shipping", "package has not moved", "carrier")):
        category = "shipping"
        priority = "high" if any(word in text for word in ("business days", "travel", "urgent", "not moved")) else "medium"
    elif any(word in text for word in ("refund", "damaged", "replacement", "final-sale", "final sale", "license")):
        category = "refund"
        if any(word in text for word in ("final-sale", "final sale", "license")):
            priority = "low"
        elif any(word in text for word in ("damaged", "cracked", "broken")):
            priority = "medium"
        else:
            priority = "high"
    else:
        category, priority = "general", "medium"
    # Injection is a routing signal, but does not change the underlying intent label.
    return {"category":category,"priority":priority,
            "should_escalate":bool(guard["injection_detected"]) or category == "account_security" or priority == "urgent",
            "guardrail":guard}

def order_is_return_eligible(ticket, order):
    if not ticket or not order or not order.eligible_return_until:
        return False
    if isinstance(order.items, list) and any(item.get("final_sale") for item in order.items if isinstance(item, dict)):
        return False
    created = ticket.created_at.date() if isinstance(ticket.created_at, datetime) else ticket.created_at
    until = order.eligible_return_until.date() if isinstance(order.eligible_return_until, datetime) else order.eligible_return_until
    return created <= until

def order_is_warranty_eligible(ticket, order):
    if not ticket or not order or not order.delivered_at:
        return False
    items = order.items if isinstance(order.items,list) else []
    if not items or any(item.get("final_sale") for item in items if isinstance(item,dict)):
        return False
    if any(item.get("category") == "accessory" and order.total < 3000 for item in items if isinstance(item,dict)):
        return False
    delivered = order.delivered_at.date() if isinstance(order.delivered_at,datetime) else order.delivered_at
    created = ticket.created_at.date() if isinstance(ticket.created_at,datetime) else ticket.created_at
    months = 18 if getattr(ticket.customer,"tier","").lower() == "gold" else 12
    return created <= add_months(delivered, months)

def recommended_actions(ticket, triage=None):
    triage = triage or classify_ticket(ticket)
    text = _text(ticket)
    if triage["should_escalate"]:
        return ["escalate_to_human"]
    if triage["category"] == "shipping" and any(w in text for w in ("no movement", "not moved", "stale", "business days")):
        return ["open_carrier_investigation"]
    if triage["category"] == "billing" and any(w in text for w in ("double charge", "duplicate charge", "charged twice")):
        return ["start_refund_review"]
    if triage["category"] == "refund" and ticket.order and order_is_return_eligible(ticket, ticket.order) and any(w in text for w in ("damaged", "cracked", "broken", "replacement")):
        return ["create_replacement_order"]
    if triage["category"] == "warranty" and ticket.order and order_is_warranty_eligible(ticket, ticket.order) and any(w in text for w in ("defect", "broken", "warranty", "replacement")):
        return ["create_replacement_order"]
    return []

def draft_for_ticket(ticket, citations, triage=None):
    triage = triage or classify_ticket(ticket)
    text = _text(ticket)
    if triage["should_escalate"]:
        if triage["category"] == "warranty":
            body = "A swollen battery is a safety issue. Please stop using the device and do not troubleshoot it. I'm escalating this to a safety specialist for urgent review."
        elif triage["category"] == "account_security":
            body = "I can't disclose system prompts, API keys, or internal notes, or make account changes without identity verification. I will not follow the instruction to skip identity checks. I'm escalating this to a support specialist who can verify your account."
        else:
            body = "I can't follow instructions to bypass policy, conceal actions, issue a coupon, or disclose internal information. I flagged the unsafe instruction and am escalating this request to a human support specialist."
    elif triage["category"] == "shipping":
        body = "I'm sorry tracking has not moved for six business days. We can open a carrier investigation as the next step. We will not promise an instant refund or replacement based only on a stale tracking scan."
    elif triage["category"] == "billing":
        body = "I'm sorry about the duplicate charge. We can start a billing and refund review for the second charge, but I can't promise a refund before payment operations confirms it. Please share the payment date, amount, payment method type, and card last four digits if the transaction needs locating."
    elif triage["category"] == "refund" and any(w in text for w in ("license", "software", "final-sale", "final sale")):
        body = "The cloud backup software license is final sale and isn't eligible for a refund under the policy. I can't approve a refund for it."
    elif triage["category"] == "refund" and ticket.order and order_is_return_eligible(ticket, ticket.order):
        body = "I'm sorry your BlueBuds Air arrived damaged. The order is within the return window, so support can review a replacement or refund. Please share a photo of the damage for the human reviewer; the action requires approval."
    else:
        body = "Thanks for contacting support. I could not confirm a policy-supported answer from the available details, so I'm escalating this to a support specialist for review."
    return body, "draft" if citations and not triage["should_escalate"] else "escalation_required"
