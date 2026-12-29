import os

import pytest
from support import JWT_SECRET

from campusbridge_agent.config import Settings
from campusbridge_agent.main import create_app
from campusbridge_agent.models.registry import ModelRegistry


@pytest.fixture
def settings():
    return Settings(
        agent_database_url=os.environ["AGENT_DATABASE_URL"],
        jwt_secret=JWT_SECRET,
        embedding_dims=8,
        langfuse_public_key=None,
        business_health_check=False,
    )


@pytest.fixture
async def app(settings):
    app = create_app(settings, models=ModelRegistry())
    async with app.router.lifespan_context(app):
        yield app
