"""Gemini LLM integration service for Resolve360 student request analysis."""

from __future__ import annotations

import json
import logging
import re
import traceback
from typing import Any

from fastapi import Depends
from google import genai
from google.genai import errors as genai_errors
from google.genai import types as genai_types
import httpx
from pydantic import BaseModel, ValidationError
from starlette.concurrency import run_in_threadpool

from app.core.config import Settings, get_settings
from app.schemas.ai_schema import (
    AnalyzeRequest,
    AnalyzeResponse,
    CategoryEnum,
    RiskAnalysisRequest,
    RiskAnalysisResponse,
    SeverityLevel,
    TriageRequest,
    TriageResponse,
)

logger = logging.getLogger(__name__)

_CODE_FENCE_PATTERN = re.compile(r"^```(?:json)?\s*|\s*```$", re.IGNORECASE)
_GOOGLE_KEY_PATTERN = re.compile(r"AIza[0-9A-Za-z\-_]{20,}")


class AIServiceError(Exception):
    """Base domain error raised by the AI service without leaking internals."""

    def __init__(
        self,
        public_message: str,
        *,
        status_code: int = 502,
        error_code: str = "AI_SERVICE_ERROR",
    ) -> None:
        super().__init__(public_message)
        self.public_message = public_message
        self.status_code = status_code
        self.error_code = error_code


class AIConfigurationError(AIServiceError):
    """Raised when Gemini API credentials or configuration are missing."""

    def __init__(self, public_message: str = "AI service is not configured.") -> None:
        super().__init__(
            public_message,
            status_code=503,
            error_code="AI_NOT_CONFIGURED",
        )


class AIAuthenticationError(AIServiceError):
    """Raised when the configured Gemini API key is rejected by Google Gemini."""

    def __init__(
        self,
        public_message: str = (
            "AI service authentication failed. Verify the configured Gemini API key."
        ),
    ) -> None:
        super().__init__(
            public_message,
            status_code=503,
            error_code="AI_INVALID_API_KEY",
        )


class AIUnsupportedModelError(AIServiceError):
    """Raised when the configured Gemini model is invalid, deprecated, or unavailable."""

    def __init__(
        self,
        public_message: str = (
            "Configured Gemini model is unsupported or unavailable for this API key."
        ),
    ) -> None:
        super().__init__(
            public_message,
            status_code=502,
            error_code="AI_UNSUPPORTED_MODEL",
        )


class AIRateLimitError(AIServiceError):
    """Raised when the upstream Gemini API rate limit or quota is exceeded."""

    def __init__(
        self,
        public_message: str = "AI service rate limit exceeded. Please try again shortly.",
    ) -> None:
        super().__init__(
            public_message,
            status_code=429,
            error_code="AI_RATE_LIMITED",
        )


class AITimeoutError(AIServiceError):
    """Raised when the upstream Gemini API call times out."""

    def __init__(
        self,
        public_message: str = "AI service request timed out. Please try again.",
    ) -> None:
        super().__init__(
            public_message,
            status_code=504,
            error_code="AI_TIMEOUT",
        )


class AIServiceUnavailableError(AIServiceError):
    """Raised when the upstream Gemini API is unreachable or temporarily overloaded."""

    def __init__(
        self,
        public_message: str = (
            "AI service is temporarily unavailable due to upstream capacity or connectivity."
        ),
    ) -> None:
        super().__init__(
            public_message,
            status_code=503,
            error_code="AI_SERVICE_UNAVAILABLE",
        )


class AIUpstreamError(AIServiceError):
    """Raised when the upstream Gemini API fails unexpectedly."""

    def __init__(
        self,
        public_message: str = "AI service is temporarily unavailable.",
    ) -> None:
        super().__init__(
            public_message,
            status_code=502,
            error_code="AI_UPSTREAM_ERROR",
        )


class AIResponseValidationError(AIServiceError):
    """Raised when the model returns malformed JSON or invalid structured fields."""

    def __init__(
        self,
        public_message: str = "AI service produced an invalid analysis payload.",
    ) -> None:
        super().__init__(
            public_message,
            status_code=502,
            error_code="AI_INVALID_RESPONSE",
        )


def _strip_markdown_fences(raw_text: str) -> str:
    return _CODE_FENCE_PATTERN.sub("", raw_text.strip()).strip()


def _sanitize_for_logs(text: str, configured_secret: str) -> str:
    """Redact API keys before writing upstream error details to logs."""
    sanitized = _GOOGLE_KEY_PATTERN.sub("[REDACTED_API_KEY]", text)
    secret = configured_secret.strip()
    if secret:
        sanitized = sanitized.replace(secret, "[REDACTED_API_KEY]")
    return sanitized


def _resolve_department(
    suggested_department: str,
    allowed_departments: list[str] | None,
    department_codes: dict[str, str] | None = None,
) -> str:
    """Validate and canonicalize suggested_department against supplied departments or short codes."""
    cleaned = suggested_department.strip()
    if not allowed_departments:
        if department_codes:
            for code, dept_name in department_codes.items():
                if code.strip().casefold() == cleaned.casefold():
                    return dept_name.strip()
        return cleaned

    lookup = {dept.strip().casefold(): dept.strip() for dept in allowed_departments}
    canonical = lookup.get(cleaned.casefold())
    if canonical is None and department_codes:
        for code, dept_name in department_codes.items():
            if code.strip().casefold() == cleaned.casefold():
                canonical = lookup.get(dept_name.strip().casefold(), dept_name.strip())
                break
    if canonical is None:
        raise AIResponseValidationError(
            "Suggested department is not in the supplied department list."
        )
    return canonical


def _build_analyze_schema(departments: list[str] | None, include_risk: bool) -> dict[str, Any]:
    """Build a JSON schema dict for Gemini structured output."""
    categories = [c.value for c in CategoryEnum]
    severities = [s.value for s in SeverityLevel]

    department_schema: dict[str, Any] = {"type": "STRING"}
    if departments:
        department_schema["enum"] = departments

    properties: dict[str, Any] = {
        "category": {"type": "STRING", "enum": categories},
        "priority": {"type": "STRING", "enum": severities},
        "urgency": {"type": "STRING", "enum": severities},
        "summary": {"type": "STRING"},
        "suggested_department": department_schema,
        "reason": {"type": "STRING"},
    }
    required = [
        "category",
        "priority",
        "urgency",
        "summary",
        "suggested_department",
        "reason",
    ]

    if include_risk:
        properties["risk_level"] = {"type": "STRING", "enum": severities}
        properties["escalation_required"] = {"type": "BOOLEAN"}
        required.extend(["risk_level", "escalation_required"])

    return {
        "type": "OBJECT",
        "properties": properties,
        "required": required,
    }


def _build_risk_schema() -> dict[str, Any]:
    """Build a JSON schema dict for Gemini risk analysis structured output."""
    severities = [s.value for s in SeverityLevel]
    return {
        "type": "OBJECT",
        "properties": {
            "risk_level": {"type": "STRING", "enum": severities},
            "escalation_required": {"type": "BOOLEAN"},
            "escalation_recommendation": {"type": "STRING"},
            "escalation_reason": {"type": "STRING"},
        },
        "required": [
            "risk_level",
            "escalation_required",
            "escalation_recommendation",
            "escalation_reason",
        ],
    }


class GeminiService:
    """Encapsulates all Gemini API calls, prompting, and structured validation."""

    _ANALYZE_SYSTEM_INSTRUCTION = (
        "You are an intelligent student support triage assistant for Resolve360, "
        "a university student request management system.\n"
        "Rules:\n"
        "1. Base your classification strictly on the student's provided request text "
        "and optional title. Do NOT invent facts, names, dates, or details not stated.\n"
        "2. Choose category from: ACADEMIC, EXAMINATION, TECHNICAL, HOSTEL, FEES, "
        "SCHOLARSHIP, INFRASTRUCTURE, GENERAL_ADMINISTRATION, OTHER.\n"
        "3. Estimate priority, urgency, and (when requested) risk_level using: "
        "LOW, MEDIUM, HIGH, CRITICAL.\n"
        "4. Write a concise one-sentence summary and a brief reason explaining the classification.\n"
        "5. If an explicit list of valid departments is supplied, suggested_department MUST "
        "be an exact match from that list. Do not invent or assume unlisted departments.\n"
        "6. Never claim that any real-world emergency has already been handled."
    )

    _RISK_SYSTEM_INSTRUCTION = (
        "You are a student safety and escalation risk analyst for Resolve360.\n"
        "Rules:\n"
        "1. Assess whether the student's request indicates a serious, safety-critical, "
        "legal, harassment, medical, mental-health, or urgent time-sensitive risk.\n"
        "2. Base your analysis strictly on the provided text without inventing facts.\n"
        "3. Return risk_level (LOW, MEDIUM, HIGH, CRITICAL), escalation_required (boolean), "
        "escalation_recommendation (next action for human support staff), and escalation_reason.\n"
        "4. NEVER claim that a real-world emergency has been handled or resolved; always "
        "frame escalation_recommendation as guidance for human staff."
    )

    def __init__(
        self,
        settings: Settings,
        client: Any | None = None,
    ) -> None:
        self._settings = settings
        self._client = client

    def _get_client(self) -> Any:
        if self._client is not None:
            return self._client

        if not self._settings.is_gemini_configured:
            raise AIConfigurationError(
                "Gemini API key is not configured on the AI service."
            )

        timeout_ms = int(self._settings.gemini_timeout_seconds * 1000)
        self._client = genai.Client(
            api_key=self._settings.gemini_api_key.get_secret_value().strip(),
            http_options=genai_types.HttpOptions(timeout=timeout_ms),
        )
        return self._client

    def _dev_traceback_suffix(self) -> str:
        if not self._settings.is_development:
            return ""
        return "\n" + _sanitize_for_logs(
            traceback.format_exc(),
            self._settings.gemini_api_key.get_secret_value(),
        ).rstrip()

    def _classify_api_error(
        self,
        exc: genai_errors.APIError,
        *,
        operation: str,
    ) -> AIServiceError:
        status_code = getattr(exc, "code", None)
        api_status = getattr(exc, "status", None)
        raw_message = getattr(exc, "message", None) or str(exc)
        safe_message = _sanitize_for_logs(
            raw_message,
            self._settings.gemini_api_key.get_secret_value(),
        )
        lowered = safe_message.lower()
        status_upper = str(api_status or "").upper()

        logger.error(
            "Gemini API call failed: operation=%s model=%s exc_class=%s status_code=%s api_status=%s message=%s%s",
            operation,
            self._settings.gemini_model,
            type(exc).__name__,
            status_code,
            api_status,
            safe_message,
            self._dev_traceback_suffix(),
        )

        if status_code == 429 or status_upper == "RESOURCE_EXHAUSTED":
            return AIRateLimitError()
        if status_code in (408, 504) or status_upper == "DEADLINE_EXCEEDED":
            return AITimeoutError()
        if (
            status_code in (401, 403)
            or status_upper in {"UNAUTHENTICATED", "PERMISSION_DENIED"}
            or "api key" in lowered
            or "api_key_invalid" in lowered
        ):
            return AIAuthenticationError()
        if status_code == 404 or status_upper == "NOT_FOUND" or (
            status_code == 400 and "model" in lowered and ("not found" in lowered or "supported" in lowered)
        ):
            return AIUnsupportedModelError()
        if status_code == 503 or status_upper == "UNAVAILABLE":
            return AIServiceUnavailableError()
        return AIUpstreamError()

    def _generate_structured_sync(
        self,
        *,
        operation: str,
        system_instruction: str,
        prompt: str,
        response_schema: dict[str, Any],
    ) -> dict[str, Any]:
        client = self._get_client()
        config = genai_types.GenerateContentConfig(
            system_instruction=system_instruction,
            temperature=0.1,
            response_mime_type="application/json",
            response_schema=response_schema,
        )

        try:
            response = client.models.generate_content(
                model=self._settings.gemini_model,
                contents=prompt,
                config=config,
            )
        except genai_errors.APIError as exc:
            raise self._classify_api_error(exc, operation=operation) from exc
        except (TimeoutError, httpx.TimeoutException) as exc:
            logger.error(
                "Gemini request timed out: operation=%s model=%s exc_class=%s%s",
                operation,
                self._settings.gemini_model,
                type(exc).__name__,
                self._dev_traceback_suffix(),
            )
            raise AITimeoutError() from exc
        except (httpx.ConnectError, httpx.NetworkError, ConnectionError) as exc:
            safe_message = _sanitize_for_logs(
                str(exc),
                self._settings.gemini_api_key.get_secret_value(),
            )
            logger.error(
                "Gemini connection failure: operation=%s model=%s exc_class=%s message=%s%s",
                operation,
                self._settings.gemini_model,
                type(exc).__name__,
                safe_message,
                self._dev_traceback_suffix(),
            )
            raise AIServiceUnavailableError() from exc
        except Exception as exc:
            safe_message = _sanitize_for_logs(
                str(exc),
                self._settings.gemini_api_key.get_secret_value(),
            )
            logger.error(
                "Unexpected error calling Gemini: operation=%s model=%s exc_class=%s message=%s%s",
                operation,
                self._settings.gemini_model,
                type(exc).__name__,
                safe_message,
                self._dev_traceback_suffix(),
            )
            raise AIUpstreamError() from exc

        return self._extract_json_payload(response, operation=operation)

    def _extract_json_payload(self, response: Any, *, operation: str) -> dict[str, Any]:
        parsed = getattr(response, "parsed", None)
        if isinstance(parsed, BaseModel):
            return parsed.model_dump()
        if isinstance(parsed, dict):
            return parsed

        raw_text = getattr(response, "text", None)
        if not isinstance(raw_text, str) or not raw_text.strip():
            logger.warning(
                "Gemini returned an empty response: operation=%s model=%s",
                operation,
                self._settings.gemini_model,
            )
            raise AIResponseValidationError("AI model returned an empty response.")

        cleaned = _strip_markdown_fences(raw_text)
        try:
            data = json.loads(cleaned)
        except json.JSONDecodeError as exc:
            logger.warning(
                "Malformed JSON received from Gemini: operation=%s model=%s exc_class=%s message=%s",
                operation,
                self._settings.gemini_model,
                type(exc).__name__,
                exc.msg,
                exc_info=self._settings.is_development,
            )
            raise AIResponseValidationError(
                "AI model returned malformed JSON output."
            ) from exc

        if not isinstance(data, dict):
            logger.warning(
                "Unexpected JSON type received from Gemini: operation=%s type=%s",
                operation,
                type(data).__name__,
            )
            raise AIResponseValidationError(
                "AI model returned an unexpected JSON structure."
            )
        return data

    @staticmethod
    def _format_request_prompt(
        *,
        request_text: str,
        title: str | None = None,
        departments: list[str] | None = None,
        department_codes: dict[str, str] | None = None,
        extra_context: dict[str, str] | None = None,
    ) -> str:
        lines: list[str] = []
        if title:
            lines.append(f"Request Title: {title}")
        lines.append(f"Student Request: {request_text}")
        if departments:
            dept_list = ", ".join(departments)
            lines.append(
                f"Allowed Departments (choose EXACTLY one from this list): [{dept_list}]"
            )
        if department_codes:
            code_hints = ", ".join(
                f"{code.strip().upper()} -> {name.strip()}"
                for code, name in department_codes.items()
                if code and name
            )
            if code_hints:
                lines.append(f"Department Short Codes: {code_hints}")
        if extra_context:
            for key, value in extra_context.items():
                lines.append(f"{key}: {value}")
        return "\n".join(lines)

    async def analyze_request(self, payload: AnalyzeRequest) -> AnalyzeResponse:
        """Perform full analysis including classification, department recommendation, and risk."""
        prompt = self._format_request_prompt(
            request_text=payload.request_text,
            title=payload.title,
            departments=payload.departments,
            department_codes=payload.department_codes,
        )
        schema = _build_analyze_schema(payload.departments, include_risk=True)

        raw_data = await run_in_threadpool(
            self._generate_structured_sync,
            operation="analyze_request",
            system_instruction=self._ANALYZE_SYSTEM_INSTRUCTION,
            prompt=prompt,
            response_schema=schema,
        )

        try:
            validated = AnalyzeResponse.model_validate(raw_data)
            canonical_dept = _resolve_department(
                validated.suggested_department,
                payload.departments,
                payload.department_codes,
            )
            return validated.model_copy(update={"suggested_department": canonical_dept})
        except ValidationError as exc:
            logger.warning(
                "AnalyzeResponse schema validation failed: operation=analyze_request errors=%s",
                exc.errors(),
            )
            raise AIResponseValidationError() from exc

    async def triage_request(self, payload: TriageRequest) -> TriageResponse:
        """Perform structured triage classification and department recommendation."""
        prompt = self._format_request_prompt(
            request_text=payload.request_text,
            title=payload.title,
            departments=payload.departments,
            department_codes=payload.department_codes,
        )
        schema = _build_analyze_schema(payload.departments, include_risk=False)

        raw_data = await run_in_threadpool(
            self._generate_structured_sync,
            operation="triage_request",
            system_instruction=self._ANALYZE_SYSTEM_INSTRUCTION,
            prompt=prompt,
            response_schema=schema,
        )

        try:
            validated = TriageResponse.model_validate(raw_data)
            canonical_dept = _resolve_department(
                validated.suggested_department,
                payload.departments,
                payload.department_codes,
            )
            return validated.model_copy(update={"suggested_department": canonical_dept})
        except ValidationError as exc:
            logger.warning(
                "TriageResponse schema validation failed: operation=triage_request errors=%s",
                exc.errors(),
            )
            raise AIResponseValidationError() from exc

    async def analyze_risk(self, payload: RiskAnalysisRequest) -> RiskAnalysisResponse:
        """Perform risk and escalation assessment for a student support request."""
        extra_context: dict[str, str] = {}
        if payload.category is not None:
            extra_context["Pre-classified Category"] = payload.category.value
        if payload.priority is not None:
            extra_context["Pre-classified Priority"] = payload.priority.value

        prompt = self._format_request_prompt(
            request_text=payload.request_text,
            title=payload.title,
            extra_context=extra_context or None,
        )
        schema = _build_risk_schema()

        raw_data = await run_in_threadpool(
            self._generate_structured_sync,
            operation="analyze_risk",
            system_instruction=self._RISK_SYSTEM_INSTRUCTION,
            prompt=prompt,
            response_schema=schema,
        )

        try:
            return RiskAnalysisResponse.model_validate(raw_data)
        except ValidationError as exc:
            logger.warning(
                "RiskAnalysisResponse schema validation failed: operation=analyze_risk errors=%s",
                exc.errors(),
            )
            raise AIResponseValidationError() from exc


def get_gemini_service(
    settings: Settings = Depends(get_settings),
) -> GeminiService:
    """FastAPI dependency provider for GeminiService."""
    return GeminiService(settings=settings)
