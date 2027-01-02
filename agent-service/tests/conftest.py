import os
from collections.abc import AsyncGenerator

import pytest
from fastapi import FastAPI
from support import OfflineSettings, offline_settings

from campusbridge_agent.main import create_app
from campusbridge_agent.models.registry import ModelRegistry


@pytest.fixture
def settings() -> OfflineSettings:
    return offline_settings(
        agent_database_url=os.environ["AGENT_DATABASE_URL"],
        embedding_dims=8,
    )


@pytest.fixture
async def app(settings: OfflineSettings) -> AsyncGenerator[FastAPI]:
    app = create_app(settings, models=ModelRegistry())
    async with app.router.lifespan_context(app):
        yield app


@pytest.fixture
def surface_id(monkeypatch: pytest.MonkeyPatch) -> str:
    """Allow scripted model responses to reference the first generated surface."""
    from uuid_utils import uuid7

    first = uuid7()
    ids = iter([first])
    monkeypatch.setattr(
        "campusbridge_agent.surfaces.service.uuid7", lambda: next(ids, None) or uuid7()
    )
    return str(first)
