from collections.abc import AsyncGenerator

import httpx
import pytest
from scripted import BusinessStub, ScriptedModel, app_with_model, http_client
from support import OfflineSettings


@pytest.fixture
async def agent(
    settings: OfflineSettings,
) -> AsyncGenerator[tuple[httpx.AsyncClient, ScriptedModel, BusinessStub]]:
    stub = BusinessStub()
    model = ScriptedModel(profile={"max_input_tokens": 48000})
    app = app_with_model(settings, model, stub)
    async with app.router.lifespan_context(app), http_client(app) as client:
        yield client, model, stub
