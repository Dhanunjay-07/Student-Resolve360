"""Supabase JWT and internal service-to-service authentication dependencies."""

from __future__ import annotations

from functools import lru_cache
import hmac
import logging

from fastapi import Depends, Header, HTTPException, status
import jwt
from jwt import PyJWKClient
from jwt.exceptions import InvalidTokenError, PyJWKClientError
from pydantic import BaseModel

from app.core.config import Settings, get_settings

logger = logging.getLogger(__name__)


class AuthenticatedPrincipal(BaseModel):
    """Verified caller identity derived exclusively from validated credentials."""

    user_id: str
    email: str | None = None
    auth_type: str


@lru_cache(maxsize=4)
def _get_jwk_client(jwks_uri: str) -> PyJWKClient:
    return PyJWKClient(jwks_uri, cache_keys=True, lifespan=300)


class SupabaseJwtVerifier:
    """Verifies Supabase-issued JWTs via JWKS (ES256/RS256) or optional HS256 secret."""

    def __init__(self, settings: Settings) -> None:
        self._settings = settings

    def verify(self, token: str) -> AuthenticatedPrincipal:
        secret = self._settings.supabase_jwt_secret.get_secret_value().strip()
        jwks_uri = self._settings.resolved_jwks_uri
        issuer = self._settings.resolved_issuer
        audience = self._settings.supabase_audience.strip() or None

        if not secret and not jwks_uri:
            raise HTTPException(
                status_code=status.HTTP_503_SERVICE_UNAVAILABLE,
                detail="Supabase JWT verification is not configured on AI service.",
            )

        decode_options = {
            "require": ["exp", "sub"],
            "verify_exp": True,
            "verify_iss": bool(issuer),
            "verify_aud": bool(audience),
        }

        try:
            if secret:
                claims = jwt.decode(
                    token,
                    secret,
                    algorithms=["HS256"],
                    issuer=issuer or None,
                    audience=audience,
                    options=decode_options,
                )
            else:
                jwk_client = _get_jwk_client(jwks_uri)
                signing_key = jwk_client.get_signing_key_from_jwt(token)
                header = jwt.get_unverified_header(token)
                alg = header.get("alg")
                if alg not in {"ES256", "RS256"}:
                    raise InvalidTokenError("Unsupported JWT signing algorithm")
                claims = jwt.decode(
                    token,
                    signing_key.key,
                    algorithms=["ES256", "RS256"],
                    issuer=issuer or None,
                    audience=audience,
                    options=decode_options,
                )
        except (InvalidTokenError, PyJWKClientError) as exc:
            logger.warning("Rejected invalid Supabase JWT: exc_class=%s", type(exc).__name__)
            raise HTTPException(
                status_code=status.HTTP_401_UNAUTHORIZED,
                detail="Invalid or expired authentication token.",
                headers={"WWW-Authenticate": "Bearer"},
            ) from exc

        subject = claims.get("sub")
        if not isinstance(subject, str) or not subject.strip():
            raise HTTPException(
                status_code=status.HTTP_401_UNAUTHORIZED,
                detail="Token subject is missing.",
                headers={"WWW-Authenticate": "Bearer"},
            )

        email = claims.get("email")
        return AuthenticatedPrincipal(
            user_id=subject.strip(),
            email=email if isinstance(email, str) else None,
            auth_type="supabase_jwt",
        )


def get_jwt_verifier(
    settings: Settings = Depends(get_settings),
) -> SupabaseJwtVerifier:
    """FastAPI dependency returning a SupabaseJwtVerifier."""
    return SupabaseJwtVerifier(settings=settings)


def require_authenticated_request(
    authorization: str | None = Header(default=None, alias="Authorization"),
    x_internal_service_token: str | None = Header(
        default=None,
        alias="X-Internal-Service-Token",
    ),
    settings: Settings = Depends(get_settings),
    verifier: SupabaseJwtVerifier = Depends(get_jwt_verifier),
) -> AuthenticatedPrincipal:
    """Authenticate requests via Supabase Bearer JWT or trusted internal service token."""
    configured_internal = settings.ai_internal_secret.get_secret_value().strip()

    if x_internal_service_token is not None:
        if not configured_internal or not hmac.compare_digest(
            x_internal_service_token.strip(),
            configured_internal,
        ):
            raise HTTPException(
                status_code=status.HTTP_401_UNAUTHORIZED,
                detail="Invalid internal service token.",
            )
        if not authorization:
            return AuthenticatedPrincipal(
                user_id="spring-boot-internal",
                auth_type="internal_service",
            )

    if not authorization or not authorization.startswith("Bearer "):
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail="Missing or invalid Authorization Bearer token.",
            headers={"WWW-Authenticate": "Bearer"},
        )

    token = authorization[7:].strip()
    if not token:
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail="Authorization Bearer token is empty.",
            headers={"WWW-Authenticate": "Bearer"},
        )

    return verifier.verify(token)
