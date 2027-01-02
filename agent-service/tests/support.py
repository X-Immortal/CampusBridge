import hashlib
from datetime import UTC, datetime, timedelta
from uuid import UUID

import jwt
from langchain_core.embeddings import Embeddings
from pydantic_settings import BaseSettings, PydanticBaseSettingsSource

from campusbridge_agent.config import Settings

PNG = "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII="

WINDOW_ID = "55ca2086-9464-4ea0-9142-8dd2ed8e2ab9"

JWT_SECRET = "test-only-jwt-secret-for-campusbridge"


def business_id(index: int) -> str:
    return f"01950000-0000-7000-8000-{index:012x}"


DEFAULT_USER_ID = business_id(101)


class OfflineSettings(Settings):
    """Use only explicit fixture values and the application's defaults."""

    @classmethod
    def settings_customise_sources(
        cls,
        settings_cls: type[BaseSettings],
        init_settings: PydanticBaseSettingsSource,
        env_settings: PydanticBaseSettingsSource,
        dotenv_settings: PydanticBaseSettingsSource,
        file_secret_settings: PydanticBaseSettingsSource,
    ) -> tuple[PydanticBaseSettingsSource, ...]:
        return (init_settings,)


def offline_settings(**overrides: object) -> OfflineSettings:
    return OfflineSettings.model_validate(
        {
            "agent_database_url": "postgresql://localhost/test",
            "jwt_secret": JWT_SECRET,
            **overrides,
        }
    )


def access_token(
    user_id: UUID | str = DEFAULT_USER_ID,
    *,
    secret: str = JWT_SECRET,
    seconds: int = 900,
    verified: bool | str = True,
    sid: str = "test-session",
    role: str = "USER",
) -> str:
    return jwt.encode(
        {
            "sub": str(user_id),
            "sid": sid,
            "role": role,
            "verified": verified,
            "exp": datetime.now(UTC) + timedelta(seconds=seconds),
        },
        secret,
        algorithm="HS256",
    )


def auth_headers(
    user_id: UUID | str = DEFAULT_USER_ID, *, verified: bool = True, sid: str = "test-session"
) -> dict[str, str]:
    return {
        "Authorization": f"Bearer {access_token(user_id, verified=verified, sid=sid)}",
        "X-Window-Id": WINDOW_ID,
    }


class HashEmbeddings(Embeddings):
    def embed_documents(self, texts: list[str]) -> list[list[float]]:
        return [self.embed_query(text) for text in texts]

    def embed_query(self, text: str) -> list[float]:
        return [(byte - 128) / 128 for byte in hashlib.sha256(text.encode()).digest()[:8]]
