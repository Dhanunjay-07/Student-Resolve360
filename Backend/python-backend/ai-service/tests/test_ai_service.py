"""Unit, authentication, and API contract tests for the Resolve360 AI microservice."""

from __future__ import annotations

from datetime import datetime, timedelta, timezone
import json
from types import SimpleNamespace
from typing import Any

from cryptography.hazmat.primitives.asymmetric import ec
from fastapi.testclient import TestClient
from google.genai import errors as genai_errors
import httpx
import jwt
from pydantic import SecretStr
import pytest

from app.core.auth import AuthenticatedPrincipal, require_authenticated_request
from app.core.config import Settings, get_settings
from app.main import create_app
from app.services.gemini_service import GeminiService, get_gemini_service

_TEST_EC_PRIVATE_KEY = ec.generate_private_key(ec.SECP256R1())
_TEST_EC_PUBLIC_KEY = _TEST_EC_PRIVATE_KEY.public_key()


class FakeModels:
    """Fake Gemini models client for deterministic unit testing."""

    def __init__(
        self,
        *,
        response_text: str | None = None,
        parsed: Any = None,
        exc: Exception | None = None,
    ) -> None:
        self._response_text = response_text
        self._parsed = parsed
        self._exc = exc
        self.calls: list[dict[str, Any]] = []

    def generate_content(self, **kwargs: Any) -> SimpleNamespace:
        self.calls.append(kwargs)
        if self._exc is not None:
            raise self._exc
        return SimpleNamespace(text=self._response_text, parsed=self._parsed)


class FakeGenAIClient:
    """Minimal fake matching google.genai.Client.models."""

    def __init__(self, models: FakeModels) -> None:
        self.models = models


def _test_settings(
    *,
    api_key: str = "test-secret-key-do-not-leak",
    supabase_url: str = "https://test-project.supabase.co",
    supabase_jwt_secret: str = "",
    ai_internal_secret: str = "internal-secret-for-tests",
) -> Settings:
    return Settings(
        gemini_api_key=SecretStr(api_key),
        gemini_model="gemini-3.5-flash-lite",
        gemini_timeout_seconds=10.0,
        supabase_url=supabase_url,
        supabase_audience="authenticated",
        supabase_jwt_secret=SecretStr(supabase_jwt_secret),
        ai_internal_secret=SecretStr(ai_internal_secret),
    )


def _build_test_client(
    fake_models: FakeModels | None = None,
    *,
    api_key: str = "test-secret-key-do-not-leak",
    bypass_auth: bool = True,
    settings: Settings | None = None,
) -> TestClient:
    resolved_settings = settings or _test_settings(api_key=api_key)
    app = create_app(settings=resolved_settings)
    app.dependency_overrides[get_settings] = lambda: resolved_settings

    if bypass_auth:
        app.dependency_overrides[require_authenticated_request] = lambda: AuthenticatedPrincipal(
            user_id="11111111-1111-1111-1111-111111111111",
            email="student@example.test",
            auth_type="supabase_jwt",
        )

    if fake_models is not None:
        fake_client = FakeGenAIClient(fake_models)
        app.dependency_overrides[get_gemini_service] = lambda: GeminiService(
            settings=resolved_settings,
            client=fake_client,
        )
    else:
        app.dependency_overrides[get_gemini_service] = lambda: GeminiService(
            settings=resolved_settings,
        )

    return TestClient(app)


def _mint_es256_token(
    *,
    sub: str = "11111111-1111-1111-1111-111111111111",
    iss: str = "https://test-project.supabase.co/auth/v1",
    aud: str = "authenticated",
    exp_offset_seconds: int = 300,
    private_key: ec.EllipticCurvePrivateKey = _TEST_EC_PRIVATE_KEY,
) -> str:
    now = datetime.now(timezone.utc)
    payload = {
        "sub": sub,
        "iss": iss,
        "aud": aud,
        "email": "student@example.test",
        "iat": int(now.timestamp()),
        "exp": int((now + timedelta(seconds=exp_offset_seconds)).timestamp()),
    }
    return jwt.encode(
        payload,
        private_key,
        algorithm="ES256",
        headers={"kid": "test-es256-kid"},
    )


def test_health_endpoint_is_public_and_does_not_expose_api_key() -> None:
    secret = "super-secret-gemini-key-12345"
    client = _build_test_client(api_key=secret, bypass_auth=False)

    response = client.get("/health")

    assert response.status_code == 200
    body = response.json()
    assert body == {
        "status": "ok",
        "service": "Resolve360 AI Service",
        "version": "1.0.0",
        "gemini_configured": True,
    }
    assert secret not in response.text


def test_health_endpoint_reports_unconfigured_when_key_missing() -> None:
    client = _build_test_client(api_key="", bypass_auth=False)

    response = client.get("/health")

    assert response.status_code == 200
    assert response.json()["gemini_configured"] is False


def test_ai_endpoints_require_authentication() -> None:
    fake_models = FakeModels(response_text="{}")
    client = _build_test_client(fake_models, bypass_auth=False)

    for path in ("/ai/analyze", "/ai/triage", "/ai/risk-analysis"):
        res = client.post(path, json={"request_text": "Portal error"})
        assert res.status_code == 401


def test_ai_endpoints_verify_supabase_es256_jwt_and_reject_expired_or_invalid_tokens(
    monkeypatch: pytest.MonkeyPatch,
) -> None:
    payload = {
        "category": "EXAMINATION",
        "priority": "HIGH",
        "urgency": "HIGH",
        "summary": "Student cannot access the examination hall ticket.",
        "suggested_department": "Examination Cell",
        "reason": "The issue directly affects examination access.",
        "risk_level": "HIGH",
        "escalation_required": True,
    }
    fake_models = FakeModels(response_text=json.dumps(payload))
    client = _build_test_client(fake_models, bypass_auth=False)

    class FakeJwkClient:
        def get_signing_key_from_jwt(self, _token: str) -> SimpleNamespace:
            return SimpleNamespace(key=_TEST_EC_PUBLIC_KEY)

    monkeypatch.setattr("app.core.auth._get_jwk_client", lambda _uri: FakeJwkClient())

    valid_token = _mint_es256_token()
    ok_res = client.post(
        "/ai/analyze",
        headers={"Authorization": f"Bearer {valid_token}"},
        json={"request_text": "I cannot access my examination hall ticket."},
    )
    assert ok_res.status_code == 200
    assert ok_res.json()["category"] == "EXAMINATION"

    expired_token = _mint_es256_token(exp_offset_seconds=-60)
    expired_res = client.post(
        "/ai/analyze",
        headers={"Authorization": f"Bearer {expired_token}"},
        json={"request_text": "I cannot access my examination hall ticket."},
    )
    assert expired_res.status_code == 401

    wrong_key = ec.generate_private_key(ec.SECP256R1())
    forged_token = _mint_es256_token(private_key=wrong_key)
    forged_res = client.post(
        "/ai/analyze",
        headers={"Authorization": f"Bearer {forged_token}"},
        json={"request_text": "I cannot access my examination hall ticket."},
    )
    assert forged_res.status_code == 401

    wrong_aud_token = _mint_es256_token(aud="wrong-audience")
    aud_res = client.post(
        "/ai/analyze",
        headers={"Authorization": f"Bearer {wrong_aud_token}"},
        json={"request_text": "I cannot access my examination hall ticket."},
    )
    assert aud_res.status_code == 401


def test_ai_endpoints_accept_valid_internal_service_token_and_reject_invalid() -> None:
    payload = {
        "category": "TECHNICAL",
        "priority": "MEDIUM",
        "urgency": "MEDIUM",
        "summary": "Hostel Wi-Fi outage.",
        "suggested_department": "IT Support",
        "reason": "Connectivity issue.",
    }
    fake_models = FakeModels(response_text=json.dumps(payload))
    client = _build_test_client(fake_models, bypass_auth=False)

    bad_res = client.post(
        "/ai/triage",
        headers={"X-Internal-Service-Token": "wrong-secret"},
        json={"request_text": "Wi-Fi is down"},
    )
    assert bad_res.status_code == 401

    ok_res = client.post(
        "/ai/triage",
        headers={"X-Internal-Service-Token": "internal-secret-for-tests"},
        json={"request_text": "Wi-Fi is down"},
    )
    assert ok_res.status_code == 200


def test_analyze_endpoint_matches_spring_boot_contract() -> None:
    payload = {
        "category": "EXAMINATION",
        "priority": "HIGH",
        "urgency": "HIGH",
        "summary": "Student cannot access the examination hall ticket.",
        "suggested_department": "Examination Cell",
        "reason": "The issue directly affects examination access.",
        "risk_level": "HIGH",
        "escalation_required": True,
    }
    fake_models = FakeModels(response_text=json.dumps(payload))
    client = _build_test_client(fake_models)

    response = client.post(
        "/ai/analyze",
        json={"request_text": "I cannot access my examination hall ticket."},
    )

    assert response.status_code == 200
    assert response.json() == payload
    assert len(fake_models.calls) == 1
    assert fake_models.calls[0]["config"].response_mime_type == "application/json"


def test_analyze_normalizes_category_and_enforces_supplied_departments() -> None:
    payload = {
        "category": "General Administration",
        "priority": "medium",
        "urgency": "low",
        "summary": "Student requests an official enrollment verification letter.",
        "suggested_department": "registrar office",
        "reason": "Administrative documentation falls under the registrar.",
        "risk_level": "low",
        "escalation_required": False,
    }
    fake_models = FakeModels(response_text=json.dumps(payload))
    client = _build_test_client(fake_models)

    response = client.post(
        "/ai/analyze",
        json={
            "request_text": "I need an enrollment verification certificate.",
            "departments": ["Registrar Office", "IT Support"],
        },
    )

    assert response.status_code == 200
    data = response.json()
    assert data["category"] == "GENERAL_ADMINISTRATION"
    assert data["priority"] == "MEDIUM"
    assert data["urgency"] == "LOW"
    assert data["risk_level"] == "LOW"
    assert data["suggested_department"] == "Registrar Office"

    sent_schema = fake_models.calls[0]["config"].response_schema
    assert sent_schema["properties"]["suggested_department"]["enum"] == [
        "Registrar Office",
        "IT Support",
    ]


def test_analyze_rejects_unlisted_department_when_departments_supplied() -> None:
    payload = {
        "category": "SCHOLARSHIP",
        "priority": "HIGH",
        "urgency": "MEDIUM",
        "summary": "Student reports delayed scholarship disbursement.",
        "suggested_department": "Nonexistent Finance Office",
        "reason": "Scholarship payment delay impacts student finances.",
        "risk_level": "MEDIUM",
        "escalation_required": False,
    }
    fake_models = FakeModels(response_text=json.dumps(payload))
    client = _build_test_client(fake_models)

    response = client.post(
        "/ai/analyze",
        json={
            "request_text": "My scholarship amount has not been credited.",
            "departments": ["Accounts & Fees", "Student Welfare"],
        },
    )

    assert response.status_code == 502
    assert response.json()["error_code"] == "AI_INVALID_RESPONSE"


def test_triage_endpoint_returns_structured_classification() -> None:
    payload = {
        "category": "HOSTEL",
        "priority": "HIGH",
        "urgency": "HIGH",
        "summary": "Water supply has been disrupted in the hostel block since morning.",
        "suggested_department": "Hostel Office",
        "reason": "Disruption of essential utilities affects student living conditions.",
    }
    fake_models = FakeModels(response_text=f"```json\n{json.dumps(payload)}\n```")
    client = _build_test_client(fake_models)

    response = client.post(
        "/ai/triage",
        json={"request_text": "No water in Hostel Block B since 6 AM."},
    )

    assert response.status_code == 200
    assert response.json() == payload


def test_risk_analysis_endpoint_returns_structured_escalation() -> None:
    payload = {
        "risk_level": "CRITICAL",
        "escalation_required": True,
        "escalation_recommendation": (
            "Assign immediately to Campus Safety and Hostel Warden for direct human follow-up."
        ),
        "escalation_reason": "Exposed live electrical wiring in a residential corridor poses a physical hazard.",
    }
    fake_models = FakeModels(response_text=json.dumps(payload))
    client = _build_test_client(fake_models)

    response = client.post(
        "/ai/risk-analysis",
        json={
            "request_text": "There are sparking exposed electrical wires near the hostel staircase.",
            "category": "INFRASTRUCTURE",
            "priority": "CRITICAL",
        },
    )

    assert response.status_code == 200
    assert response.json() == payload


def test_validation_rejects_blank_request_and_empty_departments() -> None:
    client = _build_test_client(FakeModels(response_text="{}"))

    blank_res = client.post("/ai/analyze", json={"request_text": "   "})
    assert blank_res.status_code == 422

    empty_depts_res = client.post(
        "/ai/triage",
        json={"request_text": "Portal login fails", "departments": ["   "]},
    )
    assert empty_depts_res.status_code == 422


def test_missing_api_key_returns_503() -> None:
    client = _build_test_client(api_key="")

    response = client.post(
        "/ai/analyze",
        json={"request_text": "Cannot log in to student portal."},
    )

    assert response.status_code == 503
    assert response.json()["error_code"] == "AI_NOT_CONFIGURED"


def test_malformed_json_and_invalid_enum_return_502() -> None:
    malformed_client = _build_test_client(FakeModels(response_text="{not-valid-json"))
    res_malformed = malformed_client.post(
        "/ai/analyze",
        json={"request_text": "Cannot access exam schedule."},
    )
    assert res_malformed.status_code == 502
    assert res_malformed.json()["error_code"] == "AI_INVALID_RESPONSE"

    invalid_enum_payload = {
        "category": "EXAMINATION",
        "priority": "EXTREME",
        "urgency": "HIGH",
        "summary": "Exam portal error.",
        "suggested_department": "Examination Cell",
        "reason": "Portal failure before exam.",
        "risk_level": "HIGH",
        "escalation_required": True,
    }
    invalid_enum_client = _build_test_client(
        FakeModels(response_text=json.dumps(invalid_enum_payload))
    )
    res_enum = invalid_enum_client.post(
        "/ai/analyze",
        json={"request_text": "Cannot access exam schedule."},
    )
    assert res_enum.status_code == 502
    assert res_enum.json()["error_code"] == "AI_INVALID_RESPONSE"


@pytest.mark.parametrize(
    ("exc", "expected_status", "expected_code"),
    [
        (
            genai_errors.APIError(
                401,
                {"error": {"status": "UNAUTHENTICATED", "message": "API key not valid for super-secret-key"}},
                None,
            ),
            503,
            "AI_INVALID_API_KEY",
        ),
        (
            genai_errors.APIError(
                400,
                {"error": {"status": "INVALID_ARGUMENT", "message": "API_KEY_INVALID for super-secret-key"}},
                None,
            ),
            503,
            "AI_INVALID_API_KEY",
        ),
        (
            genai_errors.APIError(
                404,
                {"error": {"status": "NOT_FOUND", "message": "Model models/bad-model is not found"}},
                None,
            ),
            502,
            "AI_UNSUPPORTED_MODEL",
        ),
        (
            genai_errors.APIError(
                429,
                {"error": {"status": "RESOURCE_EXHAUSTED", "message": "Quota exceeded for key super-secret-key"}},
                None,
            ),
            429,
            "AI_RATE_LIMITED",
        ),
        (
            genai_errors.APIError(
                503,
                {"error": {"status": "UNAVAILABLE", "message": "High demand"}},
                None,
            ),
            503,
            "AI_SERVICE_UNAVAILABLE",
        ),
        (
            genai_errors.APIError(
                500,
                {"error": {"message": "Internal failure with super-secret-key"}},
                None,
            ),
            502,
            "AI_UPSTREAM_ERROR",
        ),
        (
            httpx.ConnectError("Connection refused"),
            503,
            "AI_SERVICE_UNAVAILABLE",
        ),
        (
            TimeoutError("Request timed out"),
            504,
            "AI_TIMEOUT",
        ),
    ],
)
def test_upstream_errors_are_mapped_safely_without_leaking_details(
    exc: Exception,
    expected_status: int,
    expected_code: str,
    caplog: pytest.LogCaptureFixture,
) -> None:
    secret = "super-secret-key"
    client = _build_test_client(FakeModels(exc=exc), api_key=secret)

    with caplog.at_level("ERROR", logger="app.services.gemini_service"):
        response = client.post(
            "/ai/analyze",
            json={"request_text": "My scholarship amount has not been credited."},
        )

    assert response.status_code == expected_status
    body = response.json()
    assert body["error_code"] == expected_code
    assert secret not in response.text
    assert "Quota exceeded" not in response.text
    assert secret not in caplog.text
    assert "operation=analyze_request" in caplog.text
    assert "exc_class=" in caplog.text


def test_analyze_resolves_department_short_code_via_department_codes() -> None:
    payload = {
        "category": "EXAMINATION",
        "priority": "HIGH",
        "urgency": "HIGH",
        "summary": "Student cannot download examination hall ticket.",
        "suggested_department": "EXAM",
        "reason": "Hall ticket issues belong to Examination Department.",
        "risk_level": "HIGH",
        "escalation_required": True,
    }
    fake_models = FakeModels(response_text=json.dumps(payload))
    client = _build_test_client(fake_models)

    response = client.post(
        "/ai/analyze",
        json={
            "request_text": "I cannot download my examination hall ticket.",
            "departments": ["Examination Department", "IT Support Department"],
            "department_codes": {
                "EXAM": "Examination Department",
                "IT": "IT Support Department",
            },
        },
    )

    assert response.status_code == 200
    assert response.json()["suggested_department"] == "Examination Department"
