import os

import pytest
from langchain_core.messages import HumanMessage

from campusbridge_agent.config import Settings
from campusbridge_agent.models.registry import ModelRegistry


@pytest.mark.skipif(
    os.getenv("CAMPUSBRIDGE_REAL_MODEL_SMOKE") != "1",
    reason="Real model smoke test requires explicit opt-in and configured provider credentials",
)
async def test_configured_main_model_returns_streaming_text():
    model = ModelRegistry.from_settings(Settings.model_validate({})).main_agent
    assert model is not None, "Configure MAIN_AGENT before enabling the real model smoke test"
    chunks = [
        chunk async for chunk in model.astream([HumanMessage("请用中文说一句校园互助问候。")])
    ]
    assert any(chunk.content for chunk in chunks)
