import hashlib
from datetime import UTC, datetime, timedelta

import jwt
from langchain_core.embeddings import Embeddings

from campusbridge_agent.config import Settings

PNG = "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII="

JWT_SECRET = "test-only-jwt-secret-for-campusbridge"


class OfflineSettings(Settings):
    """Use only explicit fixture values and the application's defaults."""

    @classmethod
    def settings_customise_sources(cls, settings_cls, init_settings, **kwargs):
        return (init_settings,)


def access_token(
    user_id=101, *, secret=JWT_SECRET, seconds=900, verified=True, sid="test-session", role="USER"
):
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


def auth_headers(user_id=101, **kwargs):
    return {"Authorization": f"Bearer {access_token(user_id, **kwargs)}"}


class HashEmbeddings(Embeddings):
    def embed_documents(self, texts: list[str]) -> list[list[float]]:
        return [self.embed_query(text) for text in texts]

    def embed_query(self, text: str) -> list[float]:
        return [(byte - 128) / 128 for byte in hashlib.sha256(text.encode()).digest()[:8]]
