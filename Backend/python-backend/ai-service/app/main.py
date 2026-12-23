"""FastAPI application factory and exception handlers for Resolve360 AI Service."""

import logging

from fastapi import FastAPI, Request
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import JSONResponse

from app.core.config import Settings, configure_logging, get_settings
from app.routes.ai_routes import ai_router, health_router
from app.schemas.ai_schema import ErrorResponse
from app.services.gemini_service import AIServiceError

logger = logging.getLogger(__name__)


def create_app(settings: Settings | None = None) -> FastAPI:
    """Create and configure the FastAPI application instance."""
    resolved_settings = settings or get_settings()
    configure_logging(resolved_settings.log_level)

    application = FastAPI(
        title=resolved_settings.app_name,
        version=resolved_settings.app_version,
        description=(
            "Independent Python FastAPI + Gemini AI microservice for the "
            "Resolve360 Student Support Request Management System."
        ),
        docs_url="/docs",
        redoc_url="/redoc",
    )

    application.add_middleware(
        CORSMiddleware,
        allow_origins=resolved_settings.allowed_origins_list,
        allow_credentials=False,
        allow_methods=["GET", "POST", "OPTIONS"],
        allow_headers=["*"],
    )

    @application.exception_handler(AIServiceError)
    async def ai_service_error_handler(
        _request: Request,
        exc: AIServiceError,
    ) -> JSONResponse:
        error_payload = ErrorResponse(
            detail=exc.public_message,
            error_code=exc.error_code,
        )
        return JSONResponse(
            status_code=exc.status_code,
            content=error_payload.model_dump(),
        )

    @application.exception_handler(Exception)
    async def unhandled_exception_handler(
        _request: Request,
        exc: Exception,
    ) -> JSONResponse:
        logger.error(
            "Unhandled exception in AI service: exc_class=%s",
            type(exc).__name__,
            exc_info=resolved_settings.is_development,
        )
        error_payload = ErrorResponse(
            detail="An unexpected internal error occurred.",
            error_code="INTERNAL_SERVER_ERROR",
        )
        return JSONResponse(
            status_code=500,
            content=error_payload.model_dump(),
        )

    application.include_router(health_router)
    application.include_router(ai_router)
    return application


app = create_app()
