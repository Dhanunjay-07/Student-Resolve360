"""Application settings and logging configuration for Resolve360 AI Service."""

from functools import lru_cache
import logging
from pydantic import Field, SecretStr, field_validator
from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    """Typed environment-backed configuration."""

    model_config = SettingsConfigDict(
        env_file=".env",
        env_file_encoding="utf-8",
        case_sensitive=False,
        extra="ignore",
    )

    app_name: str = Field(default="Resolve360 AI Service")
    app_version: str = Field(default="1.0.0")
    app_env: str = Field(default="development")
    log_level: str = Field(default="INFO")

    gemini_api_key: SecretStr = Field(default=SecretStr(""))
    gemini_model: str = Field(default="gemini-3.5-flash-lite")
    gemini_timeout_seconds: float = Field(default=20.0, gt=0.0, le=28.0)

    supabase_url: str = Field(default="")
    supabase_jwks_uri: str = Field(default="")
    supabase_issuer: str = Field(default="")
    supabase_audience: str = Field(default="authenticated")
    supabase_jwt_secret: SecretStr = Field(default=SecretStr(""))
    ai_internal_secret: SecretStr = Field(default=SecretStr(""))

    cors_allowed_origins: str = Field(
        default="http://localhost:6789,http://localhost:8080,http://localhost:3000,http://localhost:5173"
    )

    @field_validator("gemini_model")
    @classmethod
    def validate_model_name(cls, value: str) -> str:
        cleaned = value.strip()
        if not cleaned:
            raise ValueError("GEMINI_MODEL must not be empty.")
        return cleaned

    @field_validator("log_level")
    @classmethod
    def validate_log_level(cls, value: str) -> str:
        cleaned = value.strip().upper()
        allowed = {"DEBUG", "INFO", "WARNING", "ERROR", "CRITICAL"}
        return cleaned if cleaned in allowed else "INFO"

    @field_validator("app_env")
    @classmethod
    def validate_app_env(cls, value: str) -> str:
        cleaned = value.strip().lower()
        return cleaned or "development"

    @property
    def is_development(self) -> bool:
        """Return True when running in a development/local environment."""
        return self.app_env in {"dev", "development", "local"}

    @property
    def resolved_jwks_uri(self) -> str:
        if self.supabase_jwks_uri.strip():
            return self.supabase_jwks_uri.strip()
        if self.supabase_url.strip():
            return f"{self.supabase_url.strip().rstrip('/')}/auth/v1/.well-known/jwks.json"
        return ""

    @property
    def resolved_issuer(self) -> str:
        if self.supabase_issuer.strip():
            return self.supabase_issuer.strip()
        if self.supabase_url.strip():
            return f"{self.supabase_url.strip().rstrip('/')}/auth/v1"
        return ""

    @property
    def allowed_origins_list(self) -> list[str]:
        """Return parsed CORS allowed origins."""
        return [
            origin.strip()
            for origin in self.cors_allowed_origins.split(",")
            if origin.strip()
        ]

    @property
    def is_gemini_configured(self) -> bool:
        """Return True when a non-placeholder Gemini API key is present."""
        raw = self.gemini_api_key.get_secret_value().strip()
        return bool(raw) and raw != "your_gemini_api_key"


def configure_logging(level: str = "INFO") -> None:
    """Configure root and application loggers once for the service."""
    resolved_level = getattr(logging, level.upper(), logging.INFO)
    logging.basicConfig(
        level=resolved_level,
        format="%(asctime)s | %(levelname)s | %(name)s | %(message)s",
    )
    logging.getLogger("app").setLevel(resolved_level)


@lru_cache
def get_settings() -> Settings:
    """Return cached Settings instance for dependency injection."""
    return Settings()
