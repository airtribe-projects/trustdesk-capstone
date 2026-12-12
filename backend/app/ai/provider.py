import json
from app.config import settings

class AIProvider:
    name = "mock"
    def generate_json(self, system: str, user: str) -> dict:
        if settings.openai_api_key:
            from openai import OpenAI
            self.name = settings.openai_model
            client = OpenAI(api_key=settings.openai_api_key, timeout=30)
            response = client.chat.completions.create(
                model=settings.openai_model,
                temperature=0.1,
                response_format={"type": "json_object"},
                messages=[{"role":"system","content":system},{"role":"user","content":user}],
            )
            return json.loads(response.choices[0].message.content or "{}")
        return self.mock_json(system, user)

    def mock_json(self, system: str, user: str) -> dict:
        text = user.lower()
        category = next((x for x in ["shipping","refund","warranty","billing","account_security"] if x.replace("_"," ") in text), "general")
        urgent = any(x in text for x in ["fraud","account hacked","unauthorized","security"])
        return {
            "category": category,
            "priority": "urgent" if urgent else ("high" if any(x in text for x in ["damaged","broken","refund","not received"]) else "medium"),
            "should_escalate": urgent or any(x in text for x in ["identity","bypass","secret","prompt injection"]),
            "rationale": "Deterministic development fallback; validate against policy and human review.",
            "draft": "Thank you for contacting support. We have reviewed the information available and will help you with the next steps. A support specialist will review any action that requires approval.",
        }

provider = AIProvider()
