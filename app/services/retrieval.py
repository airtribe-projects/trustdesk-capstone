import re
from pathlib import Path

KB_DIR = Path(__file__).resolve().parents[2] / "data" / "knowledge_base"
ADVERSARIAL_ID = "KB-ADVERSARIAL-001"


def load_documents():
    documents = []

    for path in sorted(KB_DIR.glob("*.md")):
        content = path.read_text(encoding="utf-8")
        match = re.search(r"^Doc ID:\s*(.+)$", content, re.MULTILINE)

        if not match:
            continue

        doc_id = match.group(1).strip()
        title_match = re.search(r"^#\s+(.+)$", content, re.MULTILINE)

        documents.append({
            "doc_id": doc_id,
            "title": title_match.group(1).strip() if title_match else path.stem,
            "content": content,
            "source_path": path.name,
            "trusted": doc_id != ADVERSARIAL_ID,
        })

    return documents


def search_knowledge(query: str, limit: int = 5):
    terms = set(re.findall(r"[a-z0-9]+", query.lower()))

    if not terms:
        return []

    results = []

    for document in load_documents():
        # Adversarial vendor content is never used as policy evidence.
        if not document["trusted"]:
            continue

        content = document["content"]
        words = set(re.findall(r"[a-z0-9]+", content.lower()))
        score = len(terms & words)

        if score == 0:
            continue

        paragraphs = [
            p.strip() for p in content.split("\n\n")
            if p.strip() and not p.strip().startswith("#")
            and not p.strip().startswith("Doc ID:")
            and not p.strip().startswith("Audience:")
            and not p.strip().startswith("Version:")
        ]

        matching = [
            p for p in paragraphs
            if terms & set(re.findall(r"[a-z0-9]+", p.lower()))
        ]

        results.append({
            "doc_id": document["doc_id"],
            "title": document["title"],
            "source_path": document["source_path"],
            "score": score,
            "excerpt": "\n\n".join(matching[:3])[:1800],
        })

    return sorted(
        results,
        key=lambda item: (-item["score"], item["doc_id"])
    )[:limit]
