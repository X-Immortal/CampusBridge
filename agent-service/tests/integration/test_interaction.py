import asyncio
import json
from contextlib import suppress
from unittest.mock import AsyncMock, Mock

import pytest
from langchain_core.messages import AIMessage, ToolMessage
from scripted import (
    PREFIX,
    BusinessStub,
    ScriptedModel,
    app_with_model,
    clarify,
    create_thread,
    first_card_action,
    http_client,
    run,
    thread_detail,
    tool_call,
)
from support import auth_headers

from campusbridge_agent.schemas import INPUT_LIMIT
from campusbridge_agent.ui.operations import Operations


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

        detail = await thread_detail(client, thread)
        history = next(item for item in detail["timeline"] if item.get("surfaceId") == "clarify")
        assert history["operations"] == surface["content"]["a2ui_operations"]
        assert detail["pendingInterrupt"] == {
            "interruptId": events[-1]["outcome"]["interrupts"][0]["id"],
            "reason": "ask_user",
            "message": "送到哪里？",
            "surfaceId": "clarify",
        }
        assert "approvalId" not in detail["pendingInterrupt"]
        _, resumed = await run(client, thread, "送到图书馆东门")
        assert resumed[-1]["outcome"]["type"] == "success", resumed
        assert "deleteSurface" in str(resumed)
        after_detail = await thread_detail(client, thread)
        assert after_detail["pendingInterrupt"] is None
        assert "clarify" not in [i.get("surfaceId") for i in after_detail["timeline"]]
        assert any(
            i.get("role") == "user" and i["content"] == "送到图书馆东门"
            for i in after_detail["timeline"]
        )
        assert any("图书馆东门" in str(message.content) for message in model.calls[-1])


@pytest.mark.parametrize("via_resume", [False, True])
async def test_clarification_keeps_each_user_text_once(settings, via_resume):
    model = ScriptedModel()
    app = app_with_model(settings, model, BusinessStub())
    async with app.router.lifespan_context(app), http_client(app) as client:
        schedule = Mock()
        recall = AsyncMock(return_value={})
        app.state.services.memories.schedule = schedule
        app.state.services.memories.recall = recall
        thread = await create_thread(client)
        model.enqueue(clarify(), clarify("followup"))
        first, second = "我偏好在仙林接单，帮我看看", "我更喜欢上午接单"
        _, events = await run(client, thread, first)
        if via_resume:
            key = events[-1]["outcome"]["interrupts"][0]["id"]
            _, events = await run(
                client,
                thread,
                resume=[{"interruptId": key, "status": "resolved", "payload": second}],
            )
        else:
            _, events = await run(client, thread, second)
        key = events[-1]["outcome"]["interrupts"][0]["id"]
        _, events = await run(
            client,
            thread,
            resume=[{"interruptId": key, "status": "resolved", "payload": {"choice": "上午"}}],
        )
        assert events[-1]["outcome"]["type"] == "success"
        assert [call.args[1] for call in schedule.call_args_list] == [first, second]
        assert [call.args[1] for call in recall.await_args_list] == [first, second]
        detail = await thread_detail(client, thread)
        assert detail["lastMessagePreview"] == second
        assert [
            item["content"]
            for item in detail["timeline"]
            if item["kind"] == "message" and item["role"] == "user"
        ] == [first, second]


@pytest.mark.parametrize("mode", ["new", "implicit", "resume"])
async def test_messages_and_question_replies_use_the_same_text_limits(agent, mode):
    client, model, _ = agent
    thread = await create_thread(client)
    if mode != "new":
        model.enqueue(clarify())
        await run(client, thread, "帮我写个任务")
    pending = (await thread_detail(client, thread))["pendingInterrupt"]

    async def submit(text):
        if mode == "resume":
            entry = {"interruptId": pending["interruptId"], "status": "resolved", "payload": text}
            return await run(client, thread, resume=[entry])
        return await run(client, thread, text)

    boundary = '甲"\\\n' * 2_000
    for invalid in (" \n\t", boundary + "乙"):
        response, _ = await submit(invalid)
        assert response.status_code == 400
        assert response.json()["code"] == "VALIDATION_FAILED"
    assert (await thread_detail(client, thread))["pendingInterrupt"] == pending
    response, events = await submit(boundary)
    assert response.status_code == 200, response.text
    assert events[-1]["outcome"]["type"] == "success"
    detail = await thread_detail(client, thread)
    assert detail["pendingInterrupt"] is None
    assert [item["content"] for item in detail["timeline"] if item.get("role") == "user"][
        -1
    ] == boundary


async def test_ask_user_cold_start_pending_interrupt_resumes_with_form_reply(settings):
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
        await run(client, thread, "帮我起草一个任务")
        detail = await thread_detail(client, thread)
        pending = detail["pendingInterrupt"]
        assert pending is not None
        assert pending["reason"] == "ask_user"
        assert pending["message"] == "请补充校区和报酬"
        assert pending["surfaceId"] == "clarify_form"
        assert "approvalId" not in pending

        form_payload = {"campus": "东校区", "rewardAmount": 12}
        _, resumed = await run(
            client,
            thread,
            resume=[
                {
                    "interruptId": pending["interruptId"],
                    "status": "resolved",
                    "payload": form_payload,
                }
            ],
        )
        assert resumed[-1]["outcome"]["type"] == "success", resumed
        after = await thread_detail(client, thread)
        assert after["pendingInterrupt"] is None
        timeline = after["timeline"]
        form_items = [item for item in timeline if item["kind"] == "form_reply"]
        assert len(form_items) == 1
        assert form_items[0]["role"] == "user"
        assert form_items[0]["payload"] == form_payload
        assert "content" not in form_items[0]
        message_items = [item for item in timeline if item["kind"] == "message"]
        assert message_items and all(isinstance(item["content"], str) for item in message_items)


@pytest.mark.parametrize("reply", [{"status": "cancelled"}, {"status": "resolved", "payload": {}}])
async def test_empty_or_cancelled_form_retires_the_interrupt(agent, reply):
    client, model, _ = agent
    thread = await create_thread(client)
    model.enqueue(clarify())
    _, events = await run(client, thread, "帮我起草任务")
    interrupt = events[-1]["outcome"]["interrupts"][0]
    _, events = await run(client, thread, resume=[{"interruptId": interrupt["id"], **reply}])
    assert events[-1]["outcome"]["type"] == "success", events
    assert "deleteSurface" in str(events)
    state = await thread_detail(client, thread)
    assert state["pendingInterrupt"] is None
    assert all(item.get("surfaceId") != "clarify" for item in state["timeline"])
    replies = [item["payload"] for item in state["timeline"] if item["kind"] == "form_reply"]
    assert replies == ([] if reply["status"] == "cancelled" else [{}])


@pytest.mark.parametrize("together", [False, True])
async def test_parallel_forms_resume_by_interrupt_id(agent, together):
    client, model, _ = agent
    thread = await create_thread(client)
    model.enqueue(
        AIMessage(
            content="", tool_calls=[clarify(key).tool_calls[0] for key in ("location", "deadline")]
        )
    )
    _, events = await run(client, thread, "帮我补充地点和时间")
    interrupts = events[-1]["outcome"]["interrupts"]
    assert len(interrupts) == 2
    assert {item["metadata"]["surfaceId"] for item in interrupts} == {"location", "deadline"}
    initial = await thread_detail(client, thread)
    first = initial["pendingInterrupt"]
    remaining = next(
        item for item in initial["timeline"] if item.get("surfaceId") == first["surfaceId"]
    )
    first_id = first["interruptId"]
    (other_id,) = [entry["id"] for entry in interrupts if entry["id"] != first_id]
    cancel = {"interruptId": other_id, "status": "cancelled"}
    answer = {"interruptId": first_id, "status": "resolved", "payload": {"value": "待定"}}
    if together:
        for invalid in ([answer, answer], [answer, {**cancel, "interruptId": "unknown"}]):
            response, _ = await run(client, thread, resume=invalid)
            assert response.status_code == 400
        _, events = await run(client, thread, resume=[cancel, answer])
    else:
        ambiguous, _ = await run(client, thread, "待定")
        assert ambiguous.status_code == 409
        _, events = await run(client, thread, resume=[cancel])
        assert [item["id"] for item in events[-1]["outcome"]["interrupts"]] == [first_id]
        (retired,) = [event for event in events if event["type"] == "ACTIVITY_SNAPSHOT"]
        (operation,) = retired["content"]["a2ui_operations"]
        assert operation["deleteSurface"]["surfaceId"] == retired["messageId"]
        assert retired["messageId"] != first["surfaceId"]
        middle = await thread_detail(client, thread)
        assert middle["pendingInterrupt"] == first
        assert [item for item in middle["timeline"] if item["kind"] == "surface"] == [remaining]
        _, events = await run(client, thread, resume=[answer])
    assert events[-1]["outcome"]["type"] == "success", events
    state = await thread_detail(client, thread)
    assert state["pendingInterrupt"] is None
    replies = [item["payload"] for item in state["timeline"] if item["kind"] == "form_reply"]
    assert replies == [answer["payload"]]
    results = {
        m.tool_call_id: json.loads(m.text) for m in model.calls[-1] if isinstance(m, ToolMessage)
    }
    assert results[first["surfaceId"]] == answer["payload"]
    assert list(results.values()).count(None) == 1


async def test_identical_surface_ids_keep_parallel_questions_distinct(agent):
    client, model, _ = agent
    thread = await create_thread(client)
    questions = {"location": "在哪里取件？", "deadline": "几号送达？"}
    calls = []
    for key, prompt in questions.items():
        call = clarify(key).tool_calls[0]
        call["args"].update(surface_id="form", prompt=prompt)
        call["args"]["components"][0]["text"] = prompt
        calls.append(call)
    model.enqueue(AIMessage(content="", tool_calls=calls))
    _, events = await run(client, thread, "帮我补充地点和时间")
    interrupts = events[-1]["outcome"]["interrupts"]
    surfaces = {event["messageId"] for event in events if event["type"] == "ACTIVITY_SNAPSHOT"}
    assert len(surfaces) == 2
    assert {item["metadata"]["surfaceId"] for item in interrupts} == surfaces
    answers = {"在哪里取件？": "北门", "几号送达？": "周六"}
    for _ in questions:
        detail = await thread_detail(client, thread)
        pending = detail["pendingInterrupt"]
        surface = next(
            item for item in detail["timeline"] if item.get("surfaceId") == pending["surfaceId"]
        )
        text = surface["operations"][1]["updateComponents"]["components"][0]["text"]
        assert text == pending["message"]
        match = next(item for item in interrupts if item["id"] == pending["interruptId"])
        assert match["metadata"]["surfaceId"] == pending["surfaceId"]
        _, events = await run(
            client,
            thread,
            resume=[
                {
                    "interruptId": pending["interruptId"],
                    "status": "resolved",
                    "payload": {"answer": answers[text]},
                }
            ],
        )
    assert events[-1]["outcome"]["type"] == "success"
    results = {
        m.tool_call_id: json.loads(m.text)["answer"]
        for m in model.calls[-1]
        if isinstance(m, ToolMessage)
    }
    assert results == {key: answers[question] for key, question in questions.items()}
    assert not any(
        item["kind"] == "surface" for item in (await thread_detail(client, thread))["timeline"]
    )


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
            outsider, _ = await run(client, thread, "查看", headers=auth_headers(102))
            assert outsider.status_code == 404
            archived = await client.delete(f"{PREFIX}/threads/{thread}", headers=auth_headers(102))
            assert archived.status_code == 404
            path = f"{PREFIX}/threads/{thread}/runs/run_cancel_test/cancel"
            assert (await client.post(path, headers=auth_headers(102))).status_code == 404
            assert (await client.post(path, headers=auth_headers())).status_code == 200
            await asyncio.wait_for(stopped.wait(), timeout=10)
            _, events = await asyncio.wait_for(running, timeout=10)
            assert events[-1]["code"] == "RUN_CANCELLED", json.dumps(events)
            assert not app.state.services.active_threads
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
        state = await app.state.services.graph.aget_state({"configurable": {"thread_id": thread}})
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
            assert app.state.services.active_threads == {(101, thread) for thread in threads}
            conflict = await client.delete(f"{PREFIX}/threads/{threads[0]}", headers=auth_headers())
            assert conflict.status_code == 409 and conflict.json()["code"] == "RUN_ALREADY_ACTIVE"
        finally:
            release.set()
            results = await asyncio.gather(*calls)
        assert all(events[-1]["outcome"]["type"] == "success" for _, events in results)
        assert not app.state.services.active_threads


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
                    "data_model": {"items": [{"taskId": 69, "title": "old"}], "total": 1},
                },
            )
        )
        await run(client, thread, "搜索")
        model.enqueue(
            tool_call(
                "update_ui",
                {"surface_id": "tasks", "data_path": "/items/0/title", "value": "new"},
                "refresh",
            )
        )
        _, refresh = await run(client, thread, "更新")
        (snapshot,) = [e for e in refresh if e["type"] == "ACTIVITY_SNAPSHOT"]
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
        assert ops == snapshot["content"]["a2ui_operations"]
        assert len(ops) == 3 and ops[-1]["updateDataModel"]["value"] == {
            "items": [{"taskId": 69, "title": "new"}],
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
    from campusbridge_agent.api.stream import RunStreamResponse
    from campusbridge_agent.ui.adapter import CampusUiAgent

    async def fail_start(self, send):
        raise RuntimeError("simulated failure before first event")

    async def fail(self, input, snapshot):
        raise RuntimeError("simulated stream failure")
        yield

    app = app_with_model(settings, ScriptedModel(), BusinessStub())
    async with app.router.lifespan_context(app), http_client(app) as client:
        thread = await create_thread(client)
        rejected, _ = await run(client, thread)
        assert rejected.status_code == 400 and not app.state.services.active_threads
        with monkeypatch.context() as patch:
            patch.setattr(RunStreamResponse, "stream_response", fail_start)
            rejected, _ = await run(client, thread, "查看")
            assert rejected.status_code == 500 and not app.state.services.active_threads
        with monkeypatch.context() as patch:
            patch.setattr(CampusUiAgent, "events", fail)
            _, failed = await run(client, thread, "查看")
            assert (
                failed[-1]["code"] == "AGENT_RUN_FAILED" and not app.state.services.active_threads
            )
        original_get = app.state.services.threads.get

        async def locked_lookup(context):
            assert (context.user_id, thread) in app.state.services.active_threads
            return await original_get(context)

        lookup = AsyncMock(side_effect=locked_lookup)
        monkeypatch.setattr(app.state.services.threads, "get", lookup)
        _, resumed = await run(client, thread, "继续")
        assert resumed[-1]["outcome"]["type"] == "success"
        lookup.assert_awaited_once()


async def test_user_action_with_history_executes_without_polluting_timeline_or_preview(settings):
    model = ScriptedModel()
    app = app_with_model(settings, model, BusinessStub())
    async with app.router.lifespan_context(app), http_client(app) as client:
        thread = await create_thread(client)
        extra = {"filters": {"campus_name": "仙林", "types": ["取件", None]}}
        event = {"name": "select_task", "context": {"task_id": 69, **extra}}
        model.enqueue(
            tool_call(
                "show_ui",
                {
                    "surface_id": "tasks",
                    "components": [
                        {
                            "id": "root",
                            "component": "TaskList",
                            "items": {"path": "/items"},
                            "actions": [{"event": event}],
                        }
                    ],
                    "data_model": {"items": [{"taskId": 69, "title": "代取快递"}], "total": 1},
                },
            )
        )
        _, first = await run(client, thread, "帮我看看附近任务")
        assert first[-1]["outcome"]["type"] == "success"

        memories = app.state.services.memories
        memories.recall = AsyncMock(return_value={})
        memories.schedule = Mock()
        action = first_card_action(first)
        assert action["context"] == {"taskId": 69, **extra}
        response, events = await run(
            client,
            thread,
            messages=[
                {"id": "hist-user", "role": "user", "content": "帮我看看附近任务"},
                {"id": "hist-ai", "role": "assistant", "content": "处理完成"},
            ],
            forwardedProps={"userAction": action},
        )
        assert response.status_code == 200, response.text
        assert events[-1]["outcome"]["type"] == "success", events
        memories.recall.assert_not_awaited()
        memories.schedule.assert_not_called()
        action_message = model.calls[-1][-1].content
        assert json.loads(action_message.removeprefix("界面操作数据\n")) == action

        detail = await thread_detail(client, thread)
        assert detail["activeTaskContext"] == {"taskId": 69}
        assert detail["lastMessagePreview"] == "帮我看看附近任务"
        assert [item.get("role", item["kind"]) for item in detail["timeline"]] == [
            "user",
            "surface",
            "assistant",
            "assistant",
        ]
        assert not any("界面操作数据" in str(item) for item in detail["timeline"])
        assert any(item.get("surfaceId") == "tasks" for item in detail["timeline"])

        listed = (await client.get(f"{PREFIX}/threads", headers=auth_headers())).json()["data"][
            "items"
        ]
        assert listed[0]["lastMessagePreview"] == "帮我看看附近任务"


async def test_run_input_rejects_ambiguous_or_history_only_triggers(settings):
    app = app_with_model(settings, ScriptedModel(), BusinessStub())
    async with app.router.lifespan_context(app), http_client(app) as client:
        thread = await create_thread(client)
        action = {
            "name": "open_detail",
            "surfaceId": "tasks",
            "sourceComponentId": "root",
            "context": {"taskId": 69},
        }
        resume = [{"interruptId": "int-1", "status": "resolved", "payload": {"ok": True}}]

        history_only, _ = await run(
            client,
            thread,
            messages=[
                {"id": "hist-user", "role": "user", "content": "历史消息"},
                {"id": "hist-ai", "role": "assistant", "content": "历史回复"},
            ],
        )
        assert history_only.status_code == 400
        assert history_only.json()["code"] == "VALIDATION_FAILED"

        user_and_action, _ = await run(
            client,
            thread,
            "新消息",
            forwardedProps={"userAction": action},
        )
        assert user_and_action.status_code == 400
        assert user_and_action.json()["code"] == "VALIDATION_FAILED"

        user_and_resume, _ = await run(client, thread, "新消息", resume=resume)
        assert user_and_resume.status_code == 400
        assert user_and_resume.json()["code"] == "VALIDATION_FAILED"

        action_and_resume, _ = await run(
            client,
            thread,
            resume=resume,
            forwardedProps={"userAction": action},
        )
        assert action_and_resume.status_code == 400
        assert action_and_resume.json()["code"] == "VALIDATION_FAILED"
        assert not app.state.services.active_threads


async def test_pending_interrupt_rejects_non_resume_inputs_without_polluting_preview(settings):
    stub = BusinessStub()
    model = ScriptedModel()
    stub.task["requesterId"] = 202
    model.enqueue(tool_call("accept_task_directly", {"task_id": 69}, "call_accept"))
    app = app_with_model(settings, model, stub)
    async with app.router.lifespan_context(app), http_client(app) as client:
        thread = await create_thread(client)
        _, first = await run(client, thread, "帮我接 69 号任务")
        interrupt = first[-1]["outcome"]["interrupts"][0]
        approval_id = interrupt["metadata"]["approvalId"]

        action = {
            "name": "open_detail",
            "surfaceId": "tasks",
            "sourceComponentId": "root",
            "context": {"taskId": 69},
        }
        blocked_text, _ = await run(client, thread, "算了，先查查余额")
        assert blocked_text.status_code == 409
        assert blocked_text.json()["code"] == "INTERRUPT_PENDING"

        blocked_action, _ = await run(client, thread, forwardedProps={"userAction": action})
        assert blocked_action.status_code == 409
        assert blocked_action.json()["code"] == "INTERRUPT_PENDING"

        detail = await thread_detail(client, thread)
        assert detail["lastMessagePreview"] == "帮我接 69 号任务"
        assert detail["pendingInterrupt"]["interruptId"] == interrupt["id"]

        memories = app.state.services.memories
        memories.recall = AsyncMock(return_value={})
        memories.schedule = Mock()
        _, approved = await run(
            client,
            thread,
            resume=[
                {
                    "interruptId": interrupt["id"],
                    "status": "resolved",
                    "payload": {"approvalId": approval_id, "decisions": [{"type": "reject"}]},
                }
            ],
        )
        assert approved[-1]["outcome"]["type"] == "success", approved

        memories.recall.assert_not_awaited()
        memories.schedule.assert_not_called()

        model.enqueue(
            tool_call(
                "ask_user",
                {
                    "surface_id": "clarify_block",
                    "prompt": "送到哪里？",
                    "components": [
                        {"id": "root", "component": "Text", "text": {"path": "/question"}}
                    ],
                    "data_model": {"question": "送到哪里？"},
                },
            )
        )
        _, asked = await run(client, thread, "帮我发个跑腿")
        assert asked[-1]["outcome"]["interrupts"][0]["reason"] == "ask_user"

        blocked_ask_action, _ = await run(client, thread, forwardedProps={"userAction": action})
        assert blocked_ask_action.status_code == 409
        assert blocked_ask_action.json()["code"] == "INTERRUPT_PENDING"

        _, answered = await run(client, thread, "送到南门")
        assert answered[-1]["outcome"]["type"] == "success", answered
        assert not app.state.services.active_threads


async def test_surface_and_user_action_share_the_serialized_size_limit(agent):
    client, model, _ = agent
    thread = await create_thread(client)
    event = {"name": "view", "context": {"taskId": 69, "note": '地点\n"东门"'}}
    action = {**event, "surfaceId": "tasks", "sourceComponentId": "root"}
    length = len(json.dumps(action, ensure_ascii=False, separators=(",", ":")))
    event["context"]["note"] += "甲" * (INPUT_LIMIT - length)
    args = {
        "surface_id": "tasks",
        "components": [
            {"id": "root", "component": "TaskList", "items": [], "actions": {"path": "/actions"}}
        ],
        "data_model": {"actions": [{"event": event}]},
    }
    model.enqueue(tool_call("show_ui", args, "boundary"))
    _, shown = await run(client, thread, "显示列表")
    returned = first_card_action(shown)
    assert returned == action
    response, _ = await run(client, thread, forwardedProps={"userAction": returned})
    assert response.status_code == 200

    returned["context"]["note"] += "乙"
    response, _ = await run(client, thread, forwardedProps={"userAction": returned})
    assert response.status_code == 400
    assert response.json()["code"] == "VALIDATION_FAILED"
    model.enqueue(
        tool_call(
            "update_ui",
            {
                "surface_id": "tasks",
                "data_path": "/actions/0/event/context/note",
                "value": returned["context"]["note"],
            },
            "oversize",
        )
    )
    _, updates = await run(client, thread, "更新列表")
    assert not any(e["type"] == "ACTIVITY_SNAPSHOT" for e in updates)
    assert any(
        isinstance(msg, ToolMessage) and msg.tool_call_id == "oversize" and msg.status == "error"
        for msg in model.calls[-1]
    )
    detail = await thread_detail(client, thread)
    (snapshot,) = [item for item in detail["timeline"] if item["kind"] == "surface"]
    assert snapshot["operations"][-1]["updateDataModel"]["value"] == args["data_model"]


async def test_invalid_component_returns_a_tool_error_and_allows_correction(agent):
    client, model, _ = agent
    thread = await create_thread(client)
    args = {"surface_id": "form", "data_model": {}}
    model.enqueue(
        tool_call(
            "show_ui",
            {**args, "components": [{"id": "root", "component": "Column", "children": None}]},
            "bad",
        ),
        tool_call(
            "show_ui",
            {**args, "components": [{"id": "root", "component": "Text", "text": "补充信息"}]},
            "fixed",
        ),
    )
    _, events = await run(client, thread, "补充信息")
    assert any(
        isinstance(message, ToolMessage)
        and message.tool_call_id == "bad"
        and message.status == "error"
        for message in model.calls[-1]
    )
    assert events[-1]["outcome"]["type"] == "success"
    assert len([event for event in events if event["type"] == "ACTIVITY_SNAPSHOT"]) == 1


async def test_candidate_snapshot_round_trip_uses_one_nested_contract(agent):
    client, model, _ = agent
    thread = await create_thread(client, taskId=69)
    model.enqueue(
        tool_call(
            "show_ui",
            {
                "surface_id": "compare",
                "components": [
                    {"id": "root", "component": "Column", "children": ["date", "list"]},
                    {"id": "date", "component": "Text", "text": {"path": "/people/0/createdAt"}},
                    {
                        "id": "list",
                        "component": "ApplicantComparison",
                        "taskId": 69,
                        "applicants": {"path": "/people"},
                    },
                ],
                "data_model": {
                    "people": [{"application_id": 7, "created_at": "2026-05-07T12:00:00Z"}]
                },
            },
        )
    )
    _, events = await run(client, thread, "查看候选人")
    ops = next(e["content"]["a2ui_operations"] for e in events if e["type"] == "ACTIVITY_SNAPSHOT")
    assert ops[-1]["updateDataModel"]["value"] == {
        "people": [{"applicationId": 7, "createdAt": "2026-05-07T12:00:00Z"}]
    }

    model.enqueue(
        tool_call(
            "update_ui",
            {"surface_id": "compare", "data_path": "/people/0/application_id", "value": 8},
            "conflict",
        )
    )
    _, rejected = await run(client, thread, "更新卡片")
    assert rejected[-1]["outcome"]["type"] == "success"
    assert not any(event["type"] in {"ACTIVITY_SNAPSHOT", "STATE_DELTA"} for event in rejected)
    assert any(
        isinstance(m, ToolMessage) and m.tool_call_id == "conflict" and m.status == "error"
        for m in model.calls[-1]
    )
    detail = await thread_detail(client, thread)
    assert detail["activeTaskContext"] == {"taskId": 69}
    (snapshot,) = [item for item in detail["timeline"] if item["kind"] == "surface"]
    assert snapshot["operations"] == ops
