import asyncio
import json
from contextlib import suppress

from scripted import (
    PREFIX,
    BusinessStub,
    ScriptedModel,
    app_with_model,
    create_thread,
    http_client,
    run,
    tool_call,
)
from support import auth_headers

from campusbridge_agent.ui.catalog import Operations


async def test_ask_user_emits_surface_and_accepts_natural_language_resume(settings):
    stub = BusinessStub()
    model = ScriptedModel()
    model.enqueue(
        tool_call(
            "ask_user",
            {
                "surface_id": "clarify",
                "prompt": "送到哪里？",
                "components": [{"id": "root", "component": "Text", "text": {"path": "/question"}}],
                "data_model": {"question": "送到哪里？"},
            },
        )
    )
    app = app_with_model(settings, model, stub)
    async with app.router.lifespan_context(app), http_client(app) as client:
        thread = await create_thread(client)
        _, events = await run(client, thread, "帮我想一下怎样描述取件需求")
        assert events[-1]["outcome"]["interrupts"][0]["reason"] == "ask_user", events
        surface = next(event for event in events if event["type"] == "ACTIVITY_SNAPSHOT")
        assert len(Operations.validate_python(surface["content"]["a2ui_operations"])) == 3
        _, resumed = await run(client, thread, "送到图书馆东门")
        assert resumed[-1]["outcome"]["type"] == "success", resumed
        assert any("图书馆东门" in str(message.content) for message in model.calls[-1])


async def test_running_thread_can_be_cancelled_and_concurrent_run_is_refused(settings):
    entered = asyncio.Event()
    stopped = asyncio.Event()

    class BlockingModel(ScriptedModel):
        async def _astream(self, messages, stop=None, run_manager=None, **kwargs):
            if entered.is_set():
                async for item in super()._astream(
                    messages, stop=stop, run_manager=run_manager, **kwargs
                ):
                    yield item
                return
            entered.set()
            try:
                await asyncio.Event().wait()
            finally:
                stopped.set()
            async for item in super()._astream(
                messages, stop=stop, run_manager=run_manager, **kwargs
            ):
                yield item

    app = app_with_model(settings, BlockingModel(), BusinessStub())
    async with app.router.lifespan_context(app), http_client(app) as client:
        thread = await create_thread(client)
        running = asyncio.create_task(run(client, thread, "查看", runId="run_cancel_test"))
        try:
            await asyncio.wait_for(entered.wait(), timeout=10)
            response, _ = await run(client, thread, "重复运行")
            assert response.status_code == 409, response.text
            path = f"{PREFIX}/threads/{thread}/runs/run_cancel_test/cancel"
            assert (await client.post(path, headers=auth_headers(102))).status_code == 404
            assert (await client.post(path, headers=auth_headers())).status_code == 200
            await asyncio.wait_for(stopped.wait(), timeout=10)
            _, events = await asyncio.wait_for(running, timeout=10)
            assert events[-1]["code"] == "RUN_CANCELLED", json.dumps(events)
            # A query-pool session cannot reenter a lock still held by the stream's session.
            async with app.state.database.pool.connection() as connection:
                cursor = await connection.execute(
                    "SELECT pg_try_advisory_lock(hashtextextended(%s, 63193)) AS acquired",
                    (thread,),
                )
                assert (await cursor.fetchone())["acquired"]
                await connection.execute(
                    "SELECT pg_advisory_unlock(hashtextextended(%s, 63193))", (thread,)
                )
            _, restarted = await run(client, thread, "接着查看", runId="run_after_cancel")
            assert restarted[-1]["outcome"]["type"] == "success", restarted
        finally:
            if not running.done():
                running.cancel()
                with suppress(asyncio.CancelledError):
                    await running


async def test_create_thread_from_existing_draft_renders_editor(settings):
    stub = BusinessStub()
    stub.save(42, {"title": "继续编辑", "deadline": None, "category": None, "matchingMode": None})
    app = app_with_model(settings, ScriptedModel(), stub)
    async with app.router.lifespan_context(app), http_client(app) as client:
        thread = await create_thread(client, draftId=42)
        snapshot = (await client.get(f"{PREFIX}/threads/{thread}", headers=auth_headers())).json()[
            "data"
        ]
        assert snapshot["activeDraftId"] == 42
        assert snapshot["activeDraft"]["fields"]["title"] == "继续编辑"
        assert snapshot["stateVersion"] == 1
        assert "TaskDraftEditor" in str(snapshot["uiSurfaces"]["active_draft"])
