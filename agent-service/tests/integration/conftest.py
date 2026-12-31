import asyncio
from collections.abc import AsyncGenerator
from uuid import UUID

import httpx
import pytest
from scripted import BusinessStub, ScriptedModel, app_with_model, http_client
from support import OfflineSettings

from campusbridge_agent.harness.runs import ThreadRuns
from campusbridge_agent.runtime import AgentRuntimeContext


@pytest.fixture
def stop_requested(monkeypatch: pytest.MonkeyPatch) -> asyncio.Event:
    """Synchronize a paused tool or finalizer with delivery of the HTTP Stop request."""
    requested = asyncio.Event()
    stop = ThreadRuns.stop

    async def observe(runs: ThreadRuns, context: AgentRuntimeContext, window_id: UUID) -> bool:
        requested.set()
        return await stop(runs, context, window_id)

    monkeypatch.setattr(ThreadRuns, "stop", observe)
    return requested


@pytest.fixture
async def agent(
    settings: OfflineSettings,
) -> AsyncGenerator[tuple[httpx.AsyncClient, ScriptedModel, BusinessStub]]:
    stub = BusinessStub()
    model = ScriptedModel(profile={"max_input_tokens": 48000})
    app = app_with_model(settings, model, stub)
    async with app.router.lifespan_context(app), http_client(app) as client:
        yield client, model, stub
