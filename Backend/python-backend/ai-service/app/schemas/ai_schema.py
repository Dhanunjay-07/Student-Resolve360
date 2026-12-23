"""Pydantic schemas for student support request AI analysis, triage, and risk assessment."""

from enum import Enum
import re
from pydantic import BaseModel, Field, field_validator


class CategoryEnum(str, Enum):
    """Supported student support request categories."""

    ACADEMIC = "ACADEMIC"
    EXAMINATION = "EXAMINATION"
    TECHNICAL = "TECHNICAL"
    HOSTEL = "HOSTEL"
    FEES = "FEES"
    SCHOLARSHIP = "SCHOLARSHIP"
    INFRASTRUCTURE = "INFRASTRUCTURE"
    GENERAL_ADMINISTRATION = "GENERAL_ADMINISTRATION"
    OTHER = "OTHER"


class SeverityLevel(str, Enum):
    """Standardized priority, urgency, and risk severity levels."""

    LOW = "LOW"
    MEDIUM = "MEDIUM"
    HIGH = "HIGH"
    CRITICAL = "CRITICAL"


def _normalize_enum_token(value: object) -> object:
    """Normalize enum string labels (e.g. 'General Administration' -> 'GENERAL_ADMINISTRATION')."""
    if isinstance(value, Enum):
        return value.value
    if not isinstance(value, str):
        return value
    cleaned = re.sub(r"[\s\-]+", "_", value.strip()).upper()
    return cleaned


def _strip_required_text(value: str, field_name: str) -> str:
    cleaned = value.strip()
    if not cleaned:
        raise ValueError(f"{field_name} must not be blank.")
    return cleaned


class BaseRequestInput(BaseModel):
    """Base input containing the student support request text."""

    request_text: str = Field(
        ...,
        min_length=1,
        max_length=5000,
        description="Support request description submitted by the student.",
        examples=["I cannot access my examination hall ticket."],
    )
    title: str | None = Field(
        default=None,
        max_length=250,
        description="Optional short title or subject of the support request.",
    )

    @field_validator("request_text")
    @classmethod
    def validate_request_text(cls, value: str) -> str:
        return _strip_required_text(value, "request_text")

    @field_validator("title")
    @classmethod
    def validate_title(cls, value: str | None) -> str | None:
        if value is None:
            return None
        cleaned = value.strip()
        return cleaned or None


class AnalyzeRequest(BaseRequestInput):
    """Input schema for /ai/analyze and /ai/triage."""

    departments: list[str] | None = Field(
        default=None,
        description=(
            "Optional list of valid department names supplied by the backend. "
            "When provided, suggested_department is constrained to this list."
        ),
        examples=[["Examination Department", "IT Support Department", "Accounts & Finance Department", "Student Welfare Department"]],
    )
    department_codes: dict[str, str] | None = Field(
        default=None,
        description="Optional mapping of short department codes to active department names.",
    )

    @field_validator("departments")
    @classmethod
    def validate_departments(cls, value: list[str] | None) -> list[str] | None:
        if value is None:
            return None
        deduped: list[str] = []
        seen: set[str] = set()
        for item in value:
            cleaned = item.strip()
            if not cleaned:
                continue
            key = cleaned.casefold()
            if key not in seen:
                seen.add(key)
                deduped.append(cleaned)
        if not deduped:
            raise ValueError(
                "departments must contain at least one non-blank department name when provided."
            )
        return deduped


class TriageRequest(AnalyzeRequest):
    """Input schema for /ai/triage."""


class RiskAnalysisRequest(BaseRequestInput):
    """Input schema for /ai/risk-analysis."""

    category: CategoryEnum | None = Field(
        default=None,
        description="Optional pre-classified category for additional context.",
    )
    priority: SeverityLevel | None = Field(
        default=None,
        description="Optional pre-classified priority for additional context.",
    )

    @field_validator("category", mode="before")
    @classmethod
    def normalize_category(cls, value: object) -> object:
        if value is None:
            return None
        return _normalize_enum_token(value)

    @field_validator("priority", mode="before")
    @classmethod
    def normalize_priority(cls, value: object) -> object:
        if value is None:
            return None
        return _normalize_enum_token(value)


class AnalyzeResponse(BaseModel):
    """Structured analysis response returned by /ai/analyze and consumed by Spring Boot."""

    category: CategoryEnum
    priority: SeverityLevel
    urgency: SeverityLevel
    summary: str = Field(..., min_length=1, max_length=500)
    suggested_department: str = Field(..., min_length=1, max_length=150)
    reason: str = Field(..., min_length=1, max_length=500)
    risk_level: SeverityLevel
    escalation_required: bool

    @field_validator("category", mode="before")
    @classmethod
    def normalize_category(cls, value: object) -> object:
        return _normalize_enum_token(value)

    @field_validator("priority", "urgency", "risk_level", mode="before")
    @classmethod
    def normalize_severity(cls, value: object) -> object:
        return _normalize_enum_token(value)

    @field_validator("summary", "suggested_department", "reason")
    @classmethod
    def validate_non_blank_strings(cls, value: str, info) -> str:
        return _strip_required_text(value, info.field_name)


class TriageResponse(BaseModel):
    """Structured triage classification response returned by /ai/triage."""

    category: CategoryEnum
    priority: SeverityLevel
    urgency: SeverityLevel
    summary: str = Field(..., min_length=1, max_length=500)
    suggested_department: str = Field(..., min_length=1, max_length=150)
    reason: str = Field(..., min_length=1, max_length=500)

    @field_validator("category", mode="before")
    @classmethod
    def normalize_category(cls, value: object) -> object:
        return _normalize_enum_token(value)

    @field_validator("priority", "urgency", mode="before")
    @classmethod
    def normalize_severity(cls, value: object) -> object:
        return _normalize_enum_token(value)

    @field_validator("summary", "suggested_department", "reason")
    @classmethod
    def validate_non_blank_strings(cls, value: str, info) -> str:
        return _strip_required_text(value, info.field_name)


class RiskAnalysisResponse(BaseModel):
    """Structured risk and escalation assessment response returned by /ai/risk-analysis."""

    risk_level: SeverityLevel
    escalation_required: bool
    escalation_recommendation: str = Field(..., min_length=1, max_length=500)
    escalation_reason: str = Field(..., min_length=1, max_length=500)

    @field_validator("risk_level", mode="before")
    @classmethod
    def normalize_risk_level(cls, value: object) -> object:
        return _normalize_enum_token(value)

    @field_validator("escalation_recommendation", "escalation_reason")
    @classmethod
    def validate_non_blank_strings(cls, value: str, info) -> str:
        return _strip_required_text(value, info.field_name)


class HealthResponse(BaseModel):
    """Service health response schema."""

    status: str = Field(default="ok")
    service: str
    version: str
    gemini_configured: bool


class ErrorResponse(BaseModel):
    """Standard error payload returned without leaking secrets or stack traces."""

    detail: str
    error_code: str
