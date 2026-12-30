import pytest
from scripted import BusinessStub, ScriptedModel, app_with_model, http_client


@pytest.fixture
async def agent(settings):
    stub = BusinessStub()
    model = ScriptedModel(profile={"max_input_tokens": 48000})
    app = app_with_model(settings, model, stub)
    async with app.router.lifespan_context(app), http_client(app) as client:
        yield client, model, stub
