from fastapi import APIRouter, Query

from app.services.retrieval import search_knowledge

router = APIRouter(prefix="/knowledge", tags=["Knowledge Base"])


@router.get("/search")
def knowledge_search(
    q: str = Query(..., min_length=2, max_length=500),
    limit: int = Query(default=5, ge=1, le=10),
):
    results = search_knowledge(q, limit)

    return {
        "query": q,
        "count": len(results),
        "results": results,
    }
