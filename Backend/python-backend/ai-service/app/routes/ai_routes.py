"""FastAPI routes for health checks and student support request AI analysis."""

from fastapi import APIRouter, Depends, status

from app.core.auth import AuthenticatedPrincipal, require_authenticated_request
from app.core.config import Settings, get_settings
from app.schemas.ai_schema import (
    AnalyzeRequest,
    AnalyzeResponse,
    ErrorResponse,
    HealthResponse,
    RiskAnalysisRequest,
    RiskAnalysisResponse,
    TriageRequest,
    TriageResponse,
)
from app.services.gemini_service import GeminiService, get_gemini_service

health_router = APIRouter(tags=["Health"])
ai_router = APIRouter(prefix="/ai", tags=["AI Analysis"])


@health_router.get(
    "/health",
    response_model=HealthResponse,
    status_code=status.HTTP_200_OK,
    summary="Health check",
    description="Returns service availability and whether Gemini credentials are configured.",
)
async def health_check(
    settings: Settings = Depends(get_settings),
) -> HealthResponse:
    """Return service health metadata without exposing secrets."""
    return HealthResponse(
        status="ok",
        service=settings.app_name,
        version=settings.app_version,
        gemini_configured=settings.is_gemini_configured,
    )


@ai_router.post(
    "/analyze",
    response_model=AnalyzeResponse,
    status_code=status.HTTP_200_OK,
    summary="Analyze student support request",
    description=(
        "Classifies a student support request, estimates priority and urgency, "
        "recommends a department, and evaluates escalation risk."
    ),
    responses={
        401: {"model": ErrorResponse, "description": "Missing or invalid Supabase JWT"},
        429: {"model": ErrorResponse, "description": "Gemini rate limit exceeded"},
        502: {"model": ErrorResponse, "description": "Invalid AI output or upstream failure"},
        503: {"model": ErrorResponse, "description": "AI service not configured"},
        504: {"model": ErrorResponse, "description": "Upstream Gemini timeout"},
    },
)
async def analyze_request(
    payload: AnalyzeRequest,
    _principal: AuthenticatedPrincipal = Depends(require_authenticated_request),
    gemini_service: GeminiService = Depends(get_gemini_service),
) -> AnalyzeResponse:
    """Analyze a student support request for authenticated callers."""
    return await gemini_service.analyze_request(payload)


@ai_router.post(
    "/triage",
    response_model=TriageResponse,
    status_code=status.HTTP_200_OK,
    summary="Triage student support request",
    description=(
        "Returns structured triage classification including category, priority, "
        "urgency, summary, suggested department, and brief reasoning."
    ),
    responses={
        401: {"model": ErrorResponse, "description": "Missing or invalid Supabase JWT"},
        429: {"model": ErrorResponse, "description": "Gemini rate limit exceeded"},
        502: {"model": ErrorResponse, "description": "Invalid AI output or upstream failure"},
        503: {"model": ErrorResponse, "description": "AI service not configured"},
        504: {"model": ErrorResponse, "description": "Upstream Gemini timeout"},
    },
)
async def triage_request(
    payload: TriageRequest,
    _principal: AuthenticatedPrincipal = Depends(require_authenticated_request),
    gemini_service: GeminiService = Depends(get_gemini_service),
) -> TriageResponse:
    """Triage a student support request for authenticated callers."""
    return await gemini_service.triage_request(payload)


@ai_router.post(
    "/risk-analysis",
    response_model=RiskAnalysisResponse,
    status_code=status.HTTP_200_OK,
    summary="Analyze request risk and escalation",
    description=(
        "Evaluates whether a student request requires escalation and provides a "
        "human-staff escalation recommendation and reason."
    ),
    responses={
        401: {"model": ErrorResponse, "description": "Missing or invalid Supabase JWT"},
        429: {"model": ErrorResponse, "description": "Gemini rate limit exceeded"},
        502: {"model": ErrorResponse, "description": "Invalid AI output or upstream failure"},
        503: {"model": ErrorResponse, "description": "AI service not configured"},
        504: {"model": ErrorResponse, "description": "Upstream Gemini timeout"},
    },
)
async def analyze_risk(
    payload: RiskAnalysisRequest,
    _principal: AuthenticatedPrincipal = Depends(require_authenticated_request),
    gemini_service: GeminiService = Depends(get_gemini_service),
) -> RiskAnalysisResponse:
    """Assess risk level and escalation recommendation for authenticated callers."""
    return await gemini_service.analyze_risk(payload)
