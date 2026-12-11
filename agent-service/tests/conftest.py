import os

import pytest
from support import JWT_SECRET, HashEmbeddings

from campusbridge_agent.config import Settings
from campusbridge_agent.main import create_app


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
