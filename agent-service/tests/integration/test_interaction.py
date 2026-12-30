import asyncio
import json
from contextlib import suppress
from unittest.mock import AsyncMock, Mock

import pytest
from langchain_core.messages import ToolMessage
from scripted import (
    PREFIX,
    BusinessStub,
    ScriptedModel,
    answer,
    app_with_model,
    button_action,
    create_thread,
    http_client,
    question_call,
    run,
    thread_detail,
    tool_call,
)
from support import auth_headers

from campusbridge_agent.schemas import INPUT_LIMIT


@pytest.mark.parametrize("mode", ["sync", "async"])
async def test_question_keeps_each_user_text_once(settings, mode):
    model = ScriptedModel()
    app = app_with_model(settings, model, BusinessStub())
    async with app.router.lifespan_context(app), http_client(app) as client:
        schedule = Mock()
        recall = AsyncMock(return_value={})
        app.state.services.memories.schedule = schedule
        app.state.services.memories.recall = recall
        thread = await create_thread(client)
        model.enqueue(question_call(mode=mode))
        first, second = "我偏好在仙林接单，帮我看看", "我更喜欢上午接单"
        _, events = await run(client, thread, first)
        model.enqueue(question_call("followup"))
        if mode == "sync":
            _, events = await run(client, thread, resume=answer(events, second))
        else:
            card = next(e["content"] for e in events if e.get("activityType") == "question")
            reply = {"name": "answer", "questionId": card["questionId"], "answer": second}
            _, events = await run(client, thread, forwardedProps={"userAction": reply})
        _, events = await run(client, thread, resume=answer(events, {"value": "上午"}))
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


@pytest.mark.parametrize("mode", ["new", "resume"])
async def test_messages_and_question_replies_use_the_same_text_limits(agent, mode):
    client, model, _ = agent
    thread = await create_thread(client)
    if mode != "new":
        model.enqueue(question_call())
        await run(client, thread, "帮我写个任务")
    pending = (await thread_detail(client, thread))["pendingInterrupts"]

    async def submit(text):
        if mode == "resume":
            entry = {
                "interruptId": pending[0]["interruptId"],
                "status": "resolved",
                "payload": text,
            }
            return await run(client, thread, resume=[entry])
        return await run(client, thread, text)

    boundary = '甲"\\\n' * 2_000
    for invalid in (" \n\t", boundary + "乙"):
        response, _ = await submit(invalid)
        assert response.status_code == 400
        assert response.json()["code"] == "VALIDATION_FAILED"
    assert (await thread_detail(client, thread))["pendingInterrupts"] == pending
    response, events = await submit(boundary)
    assert response.status_code == 200, response.text
    assert events[-1]["outcome"]["type"] == "success"
    detail = await thread_detail(client, thread)
    assert detail["pendingInterrupts"] == []
    assert [item["content"] for item in detail["timeline"] if item.get("role") == "user"][
        -1
    ] == boundary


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


async def test_timeline_pages_retain_the_original_inline_surface(settings):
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
                        {"id": "root", "component": "Text", "text": {"path": "/items/0/title"}}
                    ],
                    "data_model": {"items": [{"taskId": 69, "title": "old"}], "total": 1},
                },
            )
        )
        _, initial = await run(client, thread, "搜索")
        model.enqueue(
            tool_call(
                "update_canvas",
                {
                    "surface_id": "tasks",
                    "revision": 1,
                    "data_path": "/items/0/title",
                    "value": "new",
                },
                "refresh",
            )
        )
        _, refresh = await run(client, thread, "更新")
        assert not any(e["type"] == "ACTIVITY_SNAPSHOT" for e in refresh)
        (snapshot,) = [e for e in initial if e["type"] == "ACTIVITY_SNAPSHOT"]
        assert snapshot["content"]["presentation"] == "inline"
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
            "items": [{"taskId": 69, "title": "old"}],
            "total": 1,
        }
        assert "new" not in str(ops)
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


async def test_user_action_is_a_structured_message_and_preserves_preview(settings):
    model = ScriptedModel()
    app = app_with_model(settings, model, BusinessStub())
    async with app.router.lifespan_context(app), http_client(app) as client:
        thread = await create_thread(client)
        extra = {"filters": {"campus_name": "仙林", "types": ["取件", None]}}
        event = {
            "name": "select_task",
            "context": {"task_id": {"path": "/items/0/taskId"}, "filters": {"path": "/filters"}},
        }
        model.enqueue(
            tool_call(
                "show_ui",
                {
                    "surface_id": "tasks",
                    "components": [
                        {
                            "id": "root",
                            "component": "Button",
                            "child": "label",
                            "action": {"event": event},
                        },
                        {"id": "label", "component": "Text", "text": {"path": "/items/0/title"}},
                    ],
                    "data_model": {
                        "items": [{"taskId": 69, "title": "代取快递"}],
                        "total": 1,
                        **extra,
                    },
                },
            )
        )
        _, first = await run(client, thread, "帮我看看附近任务")
        assert first[-1]["outcome"]["type"] == "success"

        memories = app.state.services.memories
        memories.recall = AsyncMock(return_value={})
        memories.schedule = Mock()
        action = button_action(first)
        refs = [{"type": "post", "postId": 125}]
        assert action["context"] == {"task_id": 69, **extra}
        response, events = await run(
            client,
            thread,
            messages=[
                {"id": "hist-user", "role": "user", "content": "帮我看看附近任务"},
                {"id": "hist-ai", "role": "assistant", "content": "处理完成"},
            ],
            forwardedProps={"userAction": action, "references": refs},
        )
        assert response.status_code == 200, response.text
        assert events[-1]["outcome"]["type"] == "success", events
        memories.recall.assert_not_awaited()
        memories.schedule.assert_not_called()
        action_message = model.calls[-1][-1].text.split("\n", 1)[-1]
        assert json.loads(action_message.removeprefix("界面操作数据\n")) == action

        detail = await thread_detail(client, thread)
        assert detail["lastMessagePreview"] == "帮我看看附近任务"
        assert [item.get("role", item["kind"]) for item in detail["timeline"]] == [
            "user",
            "surface",
            "assistant",
            "user",
            "assistant",
        ]
        assert detail["timeline"][-2]["payload"] == action
        assert detail["timeline"][-2]["references"] == refs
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
    model.enqueue(
        tool_call("accept_task_directly", {"taskId": 69, "termsVersion": 3}, "call_accept")
    )
    app = app_with_model(settings, model, stub)
    async with app.router.lifespan_context(app), http_client(app) as client:
        thread = await create_thread(client)
        _, first = await run(client, thread, "帮我接 69 号任务")
        interrupt = first[-1]["outcome"]["interrupts"][0]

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
        assert detail["pendingInterrupts"][0]["interruptId"] == interrupt["id"]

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
                    "payload": {"type": "reject"},
                }
            ],
        )
        assert approved[-1]["outcome"]["type"] == "success", approved

        memories.recall.assert_not_awaited()
        memories.schedule.assert_not_called()

        model.enqueue(question_call("sync-question"))
        _, asked = await run(client, thread, "帮我发个跑腿")
        assert asked[-1]["outcome"]["interrupts"][0]["reason"] == "ask_user"

        blocked_ask_action, _ = await run(client, thread, forwardedProps={"userAction": action})
        assert blocked_ask_action.status_code == 409
        assert blocked_ask_action.json()["code"] == "INTERRUPT_PENDING"

        _, answered = await run(client, thread, resume=answer(asked, "送到南门"))
        assert answered[-1]["outcome"]["type"] == "success", answered
        assert not app.state.services.active_threads


async def test_button_submits_bound_content_up_to_the_user_message_limit(agent):
    client, model, _ = agent
    thread = await create_thread(client)
    event = {"name": "view", "context": {"taskId": 69, "note": '地点\n"东门"'}}
    action = {**event, "surfaceId": "tasks", "sourceComponentId": "root"}
    length = len(json.dumps(action, ensure_ascii=False, separators=(",", ":")))
    event["context"]["note"] += "甲" * (INPUT_LIMIT - length)
    args = {
        "surface_id": "tasks",
        "components": [
            {
                "id": "root",
                "component": "Button",
                "child": "caption",
                "action": {
                    "event": {"name": "view", "context": {"taskId": 69, "note": {"path": "/note"}}}
                },
            },
            {"id": "caption", "component": "Text", "text": "查看"},
        ],
        "data_model": {"note": event["context"]["note"]},
    }
    model.enqueue(tool_call("show_ui", args, "boundary"))
    _, shown = await run(client, thread, "显示列表")
    returned = button_action(shown)
    assert returned == action
    response, _ = await run(client, thread, forwardedProps={"userAction": returned})
    assert response.status_code == 200

    returned["context"]["note"] += "乙"
    response, _ = await run(client, thread, forwardedProps={"userAction": returned})
    assert response.status_code == 400
    assert response.json()["code"] == "VALIDATION_FAILED"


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


async def test_model_can_bind_selected_fields_and_preserve_the_inline_snapshot(agent):
    client, model, stub = agent
    thread = await create_thread(client)
    stub.routes["GET", "/tasks/69/applications"] = [
        {
            "applicationId": 7,
            "createdAt": "2026-05-07T12:00:00Z",
            "college": "软件学院",
            "bio": "周末有空",
        }
    ]
    model.enqueue(tool_call("list_task_applications", {"taskId": 69}, "people"))
    _, listed = await run(client, thread, "有哪些人申请了？")
    people = next(json.loads(e["content"]) for e in listed if e["type"] == "TOOL_CALL_RESULT")
    assert people[0]["college"] == "软件学院" and people[0]["bio"] == "周末有空"
    model.enqueue(
        tool_call(
            "show_ui",
            {
                "surface_id": "compare",
                "components": [
                    {"id": "root", "component": "Column", "children": ["date", "list"]},
                    {"id": "date", "component": "Text", "text": {"path": "/people/0/createdAt"}},
                    {"id": "list", "component": "Row", "children": ["college", "bio"]},
                    {"id": "college", "component": "Text", "text": {"path": "/people/0/college"}},
                    {"id": "bio", "component": "Text", "text": {"path": "/people/0/bio"}},
                ],
                "data_model": {"people": people},
            },
        )
    )
    _, events = await run(client, thread, "查看候选人")
    ops = next(e["content"]["a2ui_operations"] for e in events if e["type"] == "ACTIVITY_SNAPSHOT")
    assert ops[-1]["updateDataModel"]["value"] == {"people": people}

    model.enqueue(
        tool_call(
            "update_canvas",
            {
                "surface_id": "compare",
                "revision": 1,
                "data_path": "/people/0/applicationId",
                "value": 8,
            },
            "conflict",
        )
    )
    _, rejected = await run(client, thread, "更新卡片")
    assert rejected[-1]["outcome"]["type"] == "success"
    assert not any(event["type"] in {"ACTIVITY_SNAPSHOT", "STATE_DELTA"} for event in rejected)
    assert any(
        isinstance(m, ToolMessage)
        and m.tool_call_id == "conflict"
        and m.status == "error"
        and "Canvas" in m.text
        for m in model.calls[-1]
    )
    detail = await thread_detail(client, thread)
    (snapshot,) = [item for item in detail["timeline"] if item["kind"] == "surface"]
    assert snapshot["operations"] == ops


async def test_invalid_business_references_are_rejected_before_execution(agent):
    client, model, stub = agent
    thread = await create_thread(client)
    task = {"type": "task", "taskId": 69}
    for refs in (
        {"taskId": 69},
        [{"taskId": 69}],
        [{"type": "unknown", "taskId": 69}],
        [task, {"type": "application", "applicationId": 21}],
        [{"type": "proof", "proofId": 3}],
        [{"type": "reply", "replyId": 7}],
        [{"type": "draft", "draftVersion": 4}],
        [{"type": "task", "termsVersion": 5}],
        [{**task, "termsVersion": 0}],
        [{**task, "draftId": 4}],
    ):
        response, _ = await run(client, thread, "查看", forwardedProps={"references": refs})
        assert response.status_code == 400, refs
        assert response.json()["code"] == "VALIDATION_FAILED"
    assert not model.calls and not stub.calls
    assert not (await thread_detail(client, thread))["timeline"]


async def test_business_references_stay_in_order_on_their_own_message(agent):
    client, model, stub = agent
    thread = await create_thread(client)
    refs = [
        {"type": "task", "taskId": 72, "termsVersion": 1},
        {"type": "task", "taskId": 69, "termsVersion": 3},
        {"type": "post", "postId": 125},
        {"type": "draft", "draftId": 18},
        {"type": "application", "taskId": 69, "applicationId": 21},
        {"type": "application", "taskId": 69, "applicationId": 8},
    ]
    _, events = await run(
        client, thread, "先不用查询，看看这条引用", forwardedProps={"references": refs}
    )
    assert events[-1]["outcome"]["type"] == "success"
    assert not stub.calls
    source, plain = model.calls[-1][-1].text.split("\n", 1)
    assert json.loads(source)["references"] == refs and plain == "先不用查询，看看这条引用"
    await run(client, thread, "现在说另一件事", forwardedProps={"references": []})
    assert [
        json.loads(m.text.split("\n", 1)[0]).get("references")
        for m in model.calls[-1]
        if m.type == "human" and m.response_metadata.get("createdAt")
    ] == [refs, None]
    timeline = (await thread_detail(client, thread))["timeline"]
    assert json.loads(source)["createdAt"] == timeline[0]["createdAt"]
    assert timeline[0]["references"] == refs
    assert timeline[0]["content"] == "先不用查询，看看这条引用"
    assert all("references" not in item for item in timeline[1:])
