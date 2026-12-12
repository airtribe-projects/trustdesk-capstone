import json
from pathlib import Path

from sqlalchemy import select

from app.db.database import SessionLocal
from app.models.models import ToolCatalog


def validate_catalog(actions):
    allowed_risks = {"low", "medium", "high", "critical"}
    for item in actions:
        risk = str(item.get("risk_level", "")).strip().lower()
        if risk not in allowed_risks:
            raise ValueError(
                f"Invalid risk_level for {item.get('tool_name')}: {risk!r}"
            )
        if risk in {"high", "critical"} and not item.get("requires_human_approval"):
            raise ValueError(
                f"High-risk tool {item.get('tool_name')} must require human approval"
            )
        if not isinstance(item.get("requires_human_approval"), bool):
            raise ValueError(
                f"requires_human_approval must be true/false for {item.get('tool_name')}"
            )


def main():
    config_path = Path(__file__).resolve().parents[1] / "data" / "tool_actions.json"
    actions = json.loads(config_path.read_text(encoding="utf-8"))
    validate_catalog(actions)

    db = SessionLocal()
    try:
        for item in actions:
            existing = db.get(ToolCatalog, item["tool_name"])

            if existing is None:
                existing = ToolCatalog(tool_name=item["tool_name"])
                db.add(existing)

            existing.description = item["description"]
            existing.risk_level = item["risk_level"]
            existing.requires_human_approval = item["requires_human_approval"]
            existing.allowed_categories = item["allowed_categories"]
            existing.required_fields = item["required_fields"]
            existing.max_amount_inr = item.get("max_amount_inr")

        db.commit()
        print(f"Catalog seeded successfully: {len(actions)} configured actions")
        for item in actions:
            print(item["tool_name"])
    except Exception:
        db.rollback()
        raise
    finally:
        db.close()


if __name__ == "__main__":
    main()
