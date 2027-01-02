import asyncio
import json
from contextlib import suppress
from datetime import datetime

import pytest
from core_data import candidate
from langchain_core.messages import AIMessage, ToolMessage
from scripted import (
    PREFIX,
    BusinessStub,
    ScriptedModel,
    WireObject,
    answer,
    app_with_model,
    button_action,
    create_thread,
    finished,
    http_client,
    question_call,
    run,
    thread_detail,
    tool_call,
)
from support import auth_headers, business_id

from campusbridge_agent.schemas import INPUT_LIMIT


async def test_question_keeps_each_user_text_once(settings):
    model = ScriptedModel()
    app = app_with_model(settings, model, BusinessStub())
    async with app.router.lifespan_context(app), http_client(app) as client:
        thread = await create_thread(client)
        model.enqueue(question_call())
        first, second = "我偏好在仙林接单，帮我看看", "我更喜欢上午接单"
        _, events = await run(client, thread, first)
        model.enqueue(question_call("followup"))
        _, events = await run(client, thread, resume=answer(events, second))
        _, events = await run(client, thread, resume=answer(events, {"value": "上午"}))
        assert finished(events)
        detail = await thread_detail(client, thread)
        assert detail["title"] == first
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
    assert finished(events)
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
            outsider, _ = await run(client, thread, "查看", headers=auth_headers(business_id(102)))
            assert outsider.status_code == 404
            archived = await client.delete(
                f"{PREFIX}/threads/{thread}", headers=auth_headers(business_id(102))
            )
            assert archived.status_code == 404
            path = f"{PREFIX}/threads/{thread}/stop"
            assert (
                await client.post(path, headers=auth_headers(business_id(102)))
            ).status_code == 404
            assert (await client.post(path, headers=auth_headers())).status_code == 200
            await asyncio.wait_for(stopped.wait(), timeout=10)
            _, events = await asyncio.wait_for(running, timeout=10)
            assert events[-1]["code"] == "RUN_CANCELLED", json.dumps(events)
            assert not app.state.services.runs.active
            _, restarted = await run(client, thread, "接着查看", runId="run_after_cancel")
            assert finished(restarted), restarted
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
            assert set(app.state.services.runs.active) == set(threads)
            conflict = await client.delete(f"{PREFIX}/threads/{threads[0]}", headers=auth_headers())
            assert conflict.status_code == 409 and conflict.json()["code"] == "RUN_ALREADY_ACTIVE"
        finally:
            release.set()
            results = await asyncio.gather(*calls)
        assert all(finished(events) for _, events in results)
        assert not app.state.services.runs.active


async def test_timeline_pages_retain_the_original_inline_surface(surface_id, settings):
    model = ScriptedModel()
    app = app_with_model(settings, model, BusinessStub())
    async with app.router.lifespan_context(app), http_client(app) as client:
        thread = await create_thread(client)
        model.enqueue(
            tool_call(
                "show_ui",
                {
                    "components": [
                        {"id": "root", "component": "Text", "text": {"path": "/items/0/title"}}
                    ],
                    "data_model": {
                        "items": [{"taskId": business_id(69), "title": "old"}],
                        "total": 1,
                    },
                },
            )
        )
        content = (
            f"符合条件的任务如下。\n\n[附近任务](cb://surface/{surface_id})\n\n可以按距离筛选。"
        )
        model.enqueue(AIMessage(content=content))
        _, initial = await run(client, thread, "搜索")
        assert any(
            isinstance(msg, ToolMessage) and f"(cb://surface/{surface_id})" in msg.text
            for msg in model.calls[-1]
        )
        model.enqueue(
            tool_call(
                "update_canvas",
                {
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

        detail = await page()
        (inline,) = detail["referencedSurfaces"]
        assert inline["surfaceId"] == surface_id
        whole = detail["timeline"]
        single = await page(limit=1, before=whole[4]["itemId"])
        assert single["timeline"] == [whole[3]] and whole[3]["content"] == content
        assert single["referencedSurfaces"] == [inline]
        assert single["nextBefore"] == whole[3]["itemId"]
        assert [i.get("role", i["kind"]) for i in whole] == [
            "user",
            "tool_call",
            "tool_result",
            "assistant",
            "user",
            "tool_call",
            "tool_result",
            "assistant",
        ]
        assert whole[1]["name"] == "show_ui" and whole[1]["arguments"] == {}
        assert whole[2]["status"] == "success" and whole[2]["content"] == "{}"
        assert whole[5]["name"] == "update_canvas" and whole[6]["status"] == "error"
        ops = inline["operations"]
        assert ops == snapshot["content"]["a2ui_operations"]
        assert len(ops) == 3 and ops[-1]["updateDataModel"]["value"] == {
            "items": [{"taskId": business_id(69), "title": "old"}],
            "total": 1,
        }
        assert "new" not in str(ops)
        latest = await page(limit=3)
        assert "referencedSurfaces" not in latest
        assert latest["nextBefore"] == latest["timeline"][0]["itemId"]
        middle = await page(limit=3, before=latest["nextBefore"])
        first = await page(limit=3, before=middle["nextBefore"])
        assert latest["hasMore"] and middle["hasMore"] and not first["hasMore"]
        assert first["nextBefore"] is None
        assert first["timeline"] + middle["timeline"] + latest["timeline"] == whole


async def test_failed_stream_and_preparation_release_thread(settings, monkeypatch):
    from campusbridge_agent.api.stream import RunStreamResponse
    from campusbridge_agent.ui.adapter import CampusUiAgent

    async def fail_start(self, send):
        raise RuntimeError("simulated failure before first event")

    async def fail(self, input):
        raise RuntimeError("simulated stream failure")
        yield

    app = app_with_model(settings, ScriptedModel(), BusinessStub())
    async with app.router.lifespan_context(app), http_client(app) as client:
        thread = await create_thread(client)
        rejected, _ = await run(client, thread)
        assert rejected.status_code == 400 and not app.state.services.runs.active
        with monkeypatch.context() as patch:
            patch.setattr(RunStreamResponse, "stream_response", fail_start)
            rejected, _ = await run(client, thread, "查看")
            assert rejected.status_code == 500
            if active := app.state.services.runs.active.get(thread):
                await asyncio.shield(active.task)
            assert (await thread_detail(client, thread))["timeline"][-1]["content"] == "处理完成"
        with monkeypatch.context() as patch:
            patch.setattr(CampusUiAgent, "events", fail)
            _, failed = await run(client, thread, "查看")
            assert failed[-1]["code"] == "AGENT_RUN_FAILED" and not app.state.services.runs.active
        _, resumed = await run(client, thread, "继续")
        assert finished(resumed)


async def test_user_action_is_a_structured_message_and_preserves_title(settings):
    model = ScriptedModel()
    app = app_with_model(settings, model, BusinessStub())
    async with app.router.lifespan_context(app), http_client(app) as client:
        thread = await create_thread(client)
        extra = {
            "filters": {
                "campus_name": "仙林",
                "types": ["取件", None],
                "source": f"[帖子](cb://post/{business_id(125)})",
            }
        }
        event = {
            "name": "select_task",
            "context": {"task_id": {"path": "/items/0/taskId"}, "filters": {"path": "/filters"}},
        }
        model.enqueue(
            tool_call(
                "show_ui",
                {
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
                        "items": [{"taskId": business_id(69), "title": "代取快递"}],
                        "total": 1,
                        **extra,
                    },
                },
            )
        )
        _, first = await run(client, thread, "帮我看看附近任务")
        assert finished(first)

        action = button_action(first)
        assert action["context"] == {"task_id": business_id(69), **extra}
        response, events = await run(
            client,
            thread,
            forwardedProps={"userAction": action},
        )
        assert response.status_code == 200, response.text
        assert finished(events), events
        action_message = model.calls[-1][-1].text.split("\n", 1)[-1]
        assert json.loads(action_message.removeprefix("界面操作数据\n")) == action

        detail = await thread_detail(client, thread)
        assert detail["title"] == "帮我看看附近任务"
        assert [item.get("role", item["kind"]) for item in detail["timeline"]] == [
            "user",
            "tool_call",
            "tool_result",
            "assistant",
            "user",
            "assistant",
        ]
        assert detail["timeline"][-2]["payload"] == action
        latest = await client.get(f"{PREFIX}/threads/{thread}?limit=2", headers=auth_headers())
        assert latest.json()["data"]["referencedSurfaces"] == detail["referencedSurfaces"]
        assert not any("界面操作数据" in str(item) for item in detail["timeline"])
        assert detail["referencedSurfaces"][0]["surfaceId"] == action["surfaceId"]

        listed = (await client.get(f"{PREFIX}/threads", headers=auth_headers())).json()["data"][
            "items"
        ]
        assert listed[0]["title"] == "帮我看看附近任务"


async def test_run_input_rejects_ambiguous_or_history_only_triggers(settings):
    app = app_with_model(settings, ScriptedModel(), BusinessStub())
    async with app.router.lifespan_context(app), http_client(app) as client:
        thread = await create_thread(client)
        action = {
            "name": "open_detail",
            "surfaceId": business_id(80),
            "sourceComponentId": "root",
            "context": {"taskId": business_id(69)},
        }
        resume = [{"interruptId": "int-1", "status": "resolved", "payload": {"ok": True}}]

        user = {"id": "msg1", "role": "user", "content": "第一条"}
        assistant = {"id": "msg2", "role": "assistant", "content": "历史回复"}
        malformed: tuple[WireObject, ...] = (
            {"messages": [user, {**user, "id": "msg3"}]},
            {"messages": [assistant], "forwardedProps": {"userAction": action}},
            {"messages": [assistant], "forwardedProps": {"continue": True}},
            {"messages": [user], "forwardedProps": {"referneces": []}},
        )
        for body in malformed:
            response, _ = await run(client, thread, **body)
            assert response.status_code == 400 and response.json()["code"] == "VALIDATION_FAILED"
        assert not (await thread_detail(client, thread))["timeline"]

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
        assert not app.state.services.runs.active


async def test_pending_interrupts_block_form_actions_but_accept_messages(settings):
    stub = BusinessStub()
    model = ScriptedModel()
    stub.task["requesterId"] = 202
    model.enqueue(
        tool_call(
            "accept_task_directly", {"taskId": business_id(69), "termsVersion": 3}, "call_accept"
        )
    )
    app = app_with_model(settings, model, stub)
    async with app.router.lifespan_context(app), http_client(app) as client:
        thread = await create_thread(client)
        _, first = await run(client, thread, "帮我接 69 号任务")
        interrupt = first[-1]["outcome"]["interrupts"][0]

        action = {
            "name": "open_detail",
            "surfaceId": business_id(80),
            "sourceComponentId": "root",
            "context": {"taskId": business_id(69)},
        }
        blocked_action, _ = await run(client, thread, forwardedProps={"userAction": action})
        assert blocked_action.status_code == 409
        assert blocked_action.json()["code"] == "INTERRUPT_PENDING"

        detail = await thread_detail(client, thread)
        assert detail["title"] == "帮我接 69 号任务"
        assert detail["pendingInterrupts"][0]["interruptId"] == interrupt["id"]

        text = "算了，先查查余额"
        _, done = await run(client, thread, text)
        assert finished(done), done
        assert [call[:2] for call in stub.calls] == [("GET", f"/tasks/{business_id(69)}")]
        assert model.calls[-1][-1].text.endswith(text)
        (result,) = [m for m in model.calls[-1] if isinstance(m, ToolMessage)]
        assert (
            result.tool_call_id == "call_accept" and json.loads(result.text)["code"] == "REJECTED"
        )
        assert (await run(client, thread, resume=answer(first, {"type": "approve"})))[
            0
        ].status_code == 409

        model.enqueue(question_call("sync-question"))
        _, asked = await run(client, thread, "帮我发个跑腿")
        assert asked[-1]["outcome"]["interrupts"][0]["reason"] == "ask_user"

        blocked_ask_action, _ = await run(client, thread, forwardedProps={"userAction": action})
        assert blocked_ask_action.status_code == 409
        assert blocked_ask_action.json()["code"] == "INTERRUPT_PENDING"

        _, answered = await run(client, thread, resume=answer(asked, "送到南门"))
        assert finished(answered), answered
        assert not app.state.services.runs.active


async def test_button_submits_bound_content_up_to_the_user_message_limit(agent, surface_id):
    client, model, _ = agent
    thread = await create_thread(client)
    event = {"name": "view", "context": {"taskId": business_id(69), "note": '地点\n"东门"'}}
    action = {**event, "surfaceId": surface_id, "sourceComponentId": "root"}
    length = len(json.dumps(action, ensure_ascii=False, separators=(",", ":")))
    event["context"]["note"] += "甲" * (INPUT_LIMIT - length)
    args = {
        "components": [
            {
                "id": "root",
                "component": "Button",
                "child": "caption",
                "action": {
                    "event": {
                        "name": "view",
                        "context": {"taskId": business_id(69), "note": {"path": "/note"}},
                    }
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
    args = {"data_model": {}}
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
    assert finished(events)
    assert len([event for event in events if event["type"] == "ACTIVITY_SNAPSHOT"]) == 1


async def test_model_can_bind_selected_fields_and_preserve_the_inline_snapshot(surface_id, agent):
    client, model, stub = agent
    thread = await create_thread(client)
    stub.routes["GET", f"/tasks/{business_id(69)}/applications"] = [
        {
            **candidate(business_id(7), business_id(202), "小桥", "下午有空"),
            "createdAt": "2026-05-07T12:00:00Z",
        }
    ]
    model.enqueue(tool_call("list_task_applications", {"taskId": business_id(69)}, "people"))
    _, listed = await run(client, thread, "有哪些人申请了？")
    people = next(json.loads(e["content"]) for e in listed if e["type"] == "TOOL_CALL_RESULT")
    assert people[0]["college"] == "软件学院" and people[0]["bio"] == "周末有空"
    model.enqueue(
        tool_call(
            "show_ui",
            {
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
    model.enqueue(AIMessage(content=f"[候选人](cb://surface/{surface_id})"))
    _, events = await run(client, thread, "查看候选人")
    ops = next(e["content"]["a2ui_operations"] for e in events if e["type"] == "ACTIVITY_SNAPSHOT")
    assert ops[-1]["updateDataModel"]["value"] == {"people": people}

    model.enqueue(
        tool_call(
            "update_canvas",
            {
                "surface_id": surface_id,
                "revision": 1,
                "data_path": "/people/0/applicationId",
                "value": 8,
            },
            "conflict",
        )
    )
    _, rejected = await run(client, thread, "更新卡片")
    assert finished(rejected)
    assert not any(event["type"] in {"ACTIVITY_SNAPSHOT", "STATE_DELTA"} for event in rejected)
    assert any(
        isinstance(m, ToolMessage)
        and m.tool_call_id == "conflict"
        and m.status == "error"
        and "Canvas" in m.text
        for m in model.calls[-1]
    )
    detail = await thread_detail(client, thread)
    (snapshot,) = detail["referencedSurfaces"]
    assert snapshot["operations"] == ops


async def test_inline_references_stay_on_their_own_message(agent):
    client, model, stub = agent
    thread = await create_thread(client)
    text = rf"[快递\[甲\]](cb://task/{business_id(72)}?version=1)和[搬书](cb://task/{business_id(69)}?version=3)"
    _, events = await run(client, thread, text)
    assert finished(events)
    assert not stub.calls
    source, plain = model.calls[-1][-1].text.split("\n", 1)
    assert plain == text
    await run(client, thread, "现在说另一件事")
    assert model.calls[-1][-1].text.endswith("\n现在说另一件事")
    detail = await thread_detail(client, thread)
    assert detail["title"] == "快递[甲]和搬书"
    assert detail["timeline"][0]["content"] == text
    sent = datetime.fromisoformat(json.loads(source)["createdAt"])
    assert sent == datetime.fromisoformat(detail["timeline"][0]["createdAt"])
