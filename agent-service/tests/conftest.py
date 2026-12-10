import hashlib
import os
from datetime import UTC, datetime, timedelta

import jwt
import pytest
from langchain_core.embeddings import Embeddings

from campusbridge_agent.config import Settings
from campusbridge_agent.main import create_app

JWT_SECRET = "test-only-jwt-secret-for-campusbridge"


def access_token(user_id=101, *, secret=JWT_SECRET, seconds=900, verified=True, sid="test-session"):
    return jwt.encode(
        {
            "sub": str(user_id),
            "sid": sid,
            "role": "USER",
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


@pytest.fixture
def settings():
    return Settings(
        agent_database_url=os.environ["AGENT_DATABASE_URL"],
        jwt_secret=JWT_SECRET,
        embedding_dims=8,
    )


@pytest.fixture
async def app(settings):
    app = create_app(settings, embeddings=HashEmbeddings())
    async with app.router.lifespan_context(app):
        yield app
