from fastapi import APIRouter

from app.api.tickets import router as tickets_router

api_router = APIRouter()
api_router.include_router(tickets_router)

from app.api.knowledge import router as knowledge_router
api_router.include_router(knowledge_router)

from app.api.triage import router as triage_router
api_router.include_router(triage_router)

from app.api.drafts import router as drafts_router
api_router.include_router(drafts_router)

from app.api.actions import router as actions_router
api_router.include_router(actions_router)
