import secrets

from fastapi import FastAPI, Request
from fastapi.responses import JSONResponse
from fastapi.openapi.utils import get_openapi

from app.api.routes import api_router
from app.api.observability import router as observability_router
from app.core.config import settings
from app.web import router as web_router

app = FastAPI(title=settings.app_name)

app.include_router(api_router, prefix="/api")
app.include_router(observability_router, prefix="/api")
app.include_router(web_router)


@app.middleware("http")
async def require_api_token(request: Request, call_next):
    if request.url.path == "/api" or request.url.path.startswith("/api/"):
        authorization = request.headers.get("Authorization", "")
        expected = f"Bearer {settings.api_token}"

        if not secrets.compare_digest(authorization, expected):
            return JSONResponse(
                status_code=401,
                content={"detail": "Invalid or missing API token"},
                headers={"WWW-Authenticate": "Bearer"},
            )

    return await call_next(request)


@app.get("/health")
def health_check():
    return {"status": "ok", "app": settings.app_name}




# Register existing middleware-based authentication in Swagger.
def trustdesk_openapi_auth():
    if app.openapi_schema:
        return app.openapi_schema

    schema = get_openapi(
        title=app.title,
        version=app.version,
        openapi_version=app.openapi_version,
        description=app.description,
        routes=app.routes,
    )

    schema.setdefault("components", {}).setdefault(
        "securitySchemes", {}
    )["BearerAuth"] = {
        "type": "http",
        "scheme": "bearer",
        "bearerFormat": "JWT",
        "description": "Enter the existing TrustDesk API token."
    }

    for route_path, methods in schema.get("paths", {}).items():
        if route_path.startswith("/api/"):
            for operation in methods.values():
                if isinstance(operation, dict) and "responses" in operation:
                    operation["security"] = [{"BearerAuth": []}]

    app.openapi_schema = schema
    return app.openapi_schema


app.openapi = trustdesk_openapi_auth
