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

        def cold():
            return client.get(f"{PREFIX}/threads/{thread}", headers=auth_headers())

        assert "clarify" in [i.get("surfaceId") for i in (await cold()).json()["data"]["timeline"]]
        _, resumed = await run(client, thread, "送到图书馆东门")
        assert resumed[-1]["outcome"]["type"] == "success", resumed
        assert "deleteSurface" in str(resumed)
        assert "clarify" not in [
            i.get("surfaceId") for i in (await cold()).json()["data"]["timeline"]
        ]
        assert any(
            i.get("role") == "user" and i["content"] == "送到图书馆东门"
            for i in (await cold()).json()["data"]["timeline"]
        )
        assert any("图书馆东门" in str(message.content) for message in model.calls[-1])


async def test_ask_user_structured_form_reply_restores_as_form_reply_item(settings):
    stub = BusinessStub()
    model = ScriptedModel()
    model.enqueue(
        tool_call(
            "ask_user",
            {
                "surface_id": "clarify_form",
                "prompt": "请补充校区和报酬",
                "components": [{"id": "root", "component": "Text", "text": {"path": "/question"}}],
                "data_model": {"question": "请补充校区和报酬"},
            },
        )
    )
    app = app_with_model(settings, model, stub)
    async with app.router.lifespan_context(app), http_client(app) as client:
        thread = await create_thread(client)
        _, events = await run(client, thread, "帮我起草一个任务")
        interrupt_id = events[-1]["outcome"]["interrupts"][0]["id"]
        form_payload = {"campus": "东校区", "rewardAmount": 12}
        _, resumed = await run(
            client,
            thread,
            resume=[{"interruptId": interrupt_id, "status": "resolved", "payload": form_payload}],
        )
        assert resumed[-1]["outcome"]["type"] == "success", resumed
        timeline = (
            await client.get(f"{PREFIX}/threads/{thread}", headers=auth_headers())
        ).json()["data"]["timeline"]
        form_items = [item for item in timeline if item["kind"] == "form_reply"]
        assert len(form_items) == 1
        assert form_items[0]["role"] == "user"
        assert form_items[0]["payload"] == form_payload
        assert "content" not in form_items[0]
        message_items = [item for item in timeline if item["kind"] == "message"]
        assert message_items and all(isinstance(item["content"], str) for item in message_items)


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
            assert thread not in app.state.active_threads
            _, restarted = await run(client, thread, "接着查看", runId="run_after_cancel")
            assert restarted[-1]["outcome"]["type"] == "success", restarted
        finally:
            if not running.done():
                running.cancel()
                with suppress(asyncio.CancelledError):
                    await running


async def test_create_thread_from_existing_draft_stores_reference(settings):
    stub = BusinessStub()
    stub.save(42, {"title": "继续编辑", "deadline": None, "category": None, "matchingMode": None})
    app = app_with_model(settings, ScriptedModel(), stub)
    async with app.router.lifespan_context(app), http_client(app) as client:
        thread = await create_thread(client, draftId=42)
        snapshot = (await client.get(f"{PREFIX}/threads/{thread}", headers=auth_headers())).json()[
            "data"
        ]
        assert snapshot["activeDraftId"] == 42
        assert snapshot["timeline"] == []
        assert "activeDraft" not in snapshot and "stateVersion" not in snapshot
        state = await app.state.graph.aget_state({"configurable": {"thread_id": thread}})
        assert state.values["active_draft_id"] == 42 and "继续编辑" not in str(state.values)


async def test_six_live_streams_can_run_on_independent_threads(settings):
    release = asyncio.Event()
    ready = asyncio.Event()
    entered = []

    class BlockingModel(ScriptedModel):
        async def _astream(self, messages, stop=None, run_manager=None, **kwargs):
            entered.append(messages)
            if len(entered) == 6:
                ready.set()
            await release.wait()
            async for chunk in super()._astream(
                messages, stop=stop, run_manager=run_manager, **kwargs
            ):
                yield chunk

    app = app_with_model(settings, BlockingModel(), BusinessStub())
    async with app.router.lifespan_context(app), http_client(app) as client:
        threads = [await create_thread(client) for _ in range(6)]
        calls = [asyncio.create_task(run(client, thread, "查询")) for thread in threads]
        try:
            await asyncio.wait_for(ready.wait(), 10)
            assert app.state.active_threads == set(threads)
            conflict = await client.delete(f"{PREFIX}/threads/{threads[0]}", headers=auth_headers())
            assert conflict.status_code == 409 and conflict.json()["code"] == "RUN_ALREADY_ACTIVE"
        finally:
            release.set()
            results = await asyncio.gather(*calls)
        assert all(events[-1]["outcome"]["type"] == "success" for _, events in results)
        assert not app.state.active_threads


async def test_timeline_paginates_messages_and_latest_surface_in_original_position(settings):
    model = ScriptedModel()
    app = app_with_model(settings, model, BusinessStub())
    async with app.router.lifespan_context(app), http_client(app) as client:
        thread = await create_thread(client)
        model.enqueue(
            tool_call(
                "show_ui",
                {
                    "surface_id": "tasks",
                    "components": [
                        {"id": "root", "component": "TaskList", "items": {"path": "/items"}}
                    ],
                    "data_model": {"items": ["old"], "total": 1},
                },
            )
        )
        await run(client, thread, "搜索")
        model.enqueue(
            tool_call(
                "update_ui",
                {"surface_id": "tasks", "data_path": "/items/0", "value": "new"},
                "refresh",
            )
        )
        await run(client, thread, "更新")
        path = f"{PREFIX}/threads/{thread}"

        async def page(**params):
            response = await client.get(path, params=params, headers=auth_headers())
            assert response.status_code == 200
            return response.json()["data"]

        whole = (await page())["timeline"]
        assert [i.get("role", i["kind"]) for i in whole] == [
            "user",
            "surface",
            "assistant",
            "user",
            "assistant",
        ]
        assert [i["createdAt"] for i in whole] == sorted(i["createdAt"] for i in whole)
        ops = whole[1]["operations"]
        assert len(ops) == 3 and ops[-1]["updateDataModel"]["value"] == {
            "items": ["new"],
            "total": 1,
        }
        assert "old" not in str(ops)
        latest = await page(limit=2)
        middle = await page(limit=2, before=latest["nextBefore"])
        first = await page(limit=2, before=middle["nextBefore"])
        assert latest["hasMore"] and middle["hasMore"] and not first["hasMore"]
        assert first["nextBefore"] is None
        assert first["timeline"] + middle["timeline"] + latest["timeline"] == whole


async def test_failed_stream_and_preparation_release_thread(settings, monkeypatch):
    from campusbridge_agent.ui.adapter import CampusUiAgent

    async def fail(self, input, snapshot):
        raise RuntimeError("simulated stream failure")
        yield

    app = app_with_model(settings, ScriptedModel(), BusinessStub())
    async with app.router.lifespan_context(app), http_client(app) as client:
        thread = await create_thread(client)
        rejected, _ = await run(client, thread)
        assert rejected.status_code == 400 and not app.state.active_threads
        with monkeypatch.context() as patch:
            patch.setattr(CampusUiAgent, "events", fail)
            _, failed = await run(client, thread, "查看")
            assert failed[-1]["code"] == "AGENT_RUN_FAILED" and not app.state.active_threads
        _, resumed = await run(client, thread, "继续")
        assert resumed[-1]["outcome"]["type"] == "success"
