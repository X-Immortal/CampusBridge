import asyncio
import json
from collections import Counter

import pytest
from core_data import error_response
from langchain_core.messages import AIMessage, AIMessageChunk, HumanMessage, ToolMessage
from langgraph.constants import END
from scripted import (
    PREFIX,
    BusinessStub,
    ScriptedModel,
    answer,
    app_with_model,
    create_thread,
    finished,
    http_client,
    paused_model,
    question_call,
    run,
    task_fields,
    thread_detail,
    tool_call,
)
from sqlalchemy.exc import SQLAlchemyError
from support import auth_headers, business_id

from campusbridge_agent.clients.generated.models.error_response_code import ErrorResponseCode
from campusbridge_agent.harness.state import graph_config


def uri(thread, action):
    return f"{PREFIX}/threads/{thread}/{action}"


def text_input(text):
    return {"messages": [{"id": "local", "role": "user", "content": text}]}


def steer(client, thread, text):
    return client.post(uri(thread, "steer"), json=text_input(text), headers=auth_headers())


def stop(client, thread):
    return client.post(uri(thread, "stop"), headers=auth_headers())


def proceed(client, thread):
    return run(client, thread, forwardedProps={"continue": True})


async def test_steer_near_completion_enters_original_stream_as_a_new_user_message(settings):
    model, entered, release = paused_model()
    model.enqueue(AIMessage(content="已查到"), AIMessage(content="只看今晚"))
    app = app_with_model(settings, model, BusinessStub())
    async with app.router.lifespan_context(app), http_client(app) as client, asyncio.timeout(20):
        thread = await create_thread(client)
        running = asyncio.create_task(run(client, thread, "找任务", runId="current"))
        await entered.wait()
        try:
            request = text_input("只看今晚的")
            assert (
                await client.post(
                    uri(thread, "steer"), json=request, headers=auth_headers(business_id(102))
                )
            ).status_code == 404
            response = await steer(client, thread, "只看今晚的")
            assert response.status_code == 200, response.text
            assert (await steer(client, thread, "只看仙林")).status_code == 200
            pending = await thread_detail(client, thread)
            assert [i["content"] for i in pending["timeline"]][-2:] == ["只看今晚的", "只看仙林"]
        finally:
            release.set()
        _, events = await running
        assert finished(events), events
        assert [m.content for m in model.calls[0]] == [
            m.content for m in model.calls[-1][: len(model.calls[0])]
        ]
        assert (
            sum(e["type"] == "RUN_STARTED" for e in events)
            == sum(e["type"] == "RUN_FINISHED" for e in events)
            == 1
        )
        detail = await thread_detail(client, thread)
        assert [m["content"] for m in detail["timeline"] if m["role"] == "user"] == [
            "找任务",
            "只看今晚的",
            "只看仙林",
        ]
        assert detail["title"] == "找任务"
        start = events[0]["metadata"]["turnStartedAt"]
        assert pending["turnStartedAt"] == start
        assert all(row["turnStartedAt"] == start for row in detail["timeline"])
        assert [row["content"] for row in detail["timeline"] if "durationMs" in row] == ["只看今晚"]
        assert [
            m.text.split("\n", 1)[-1]
            for m in model.calls[-1]
            if isinstance(m, HumanMessage) and m.response_metadata.get("createdAt")
        ] == [
            "找任务",
            "只看今晚的",
            "只看仙林",
        ]
        assert (await steer(client, thread, "下一轮")).json()["code"] == "BUSINESS_CONFLICT"


async def test_continue_requires_unfinished_work(agent):
    client, model, _ = agent
    thread = await create_thread(client)
    for text in (None, "帮我看看"):
        if text:
            await run(client, thread, text)
        assert not (await thread_detail(client, thread))["canContinue"]
        response, _ = await proceed(client, thread)
        assert response.status_code == 409 and response.json()["code"] == "BUSINESS_CONFLICT"
    assert len(model.calls) == 1
    assert (await stop(client, thread)).json()["data"] == {"cancelled": False}
    assert not (await thread_detail(client, thread))["canContinue"]


async def test_expiry_keeps_accepted_steer_and_finishes_the_inflight_write(settings):
    writing, expire, release = asyncio.Event(), asyncio.Event(), asyncio.Event()
    expired = asyncio.Event()

    async def observe_response(response):
        if response.status_code == 401:
            expired.set()

    class Parallel(BusinessStub):
        async def respond(self, request):
            if request.method == "POST":
                writing.set()
                await release.wait()
            else:
                await expire.wait()
            return await super().respond(request)

    model, stub = ScriptedModel(), Parallel()
    stub.routes["GET", f"/task-drafts/{business_id(7)}"] = error_response(
        401, ErrorResponseCode.AUTHENTICATION_REQUIRED, "请重新登录"
    )
    model.enqueue(
        AIMessage(
            content="",
            tool_calls=[
                tool_call("create_task_draft", {"title": "取件"}, "create").tool_calls[0],
                tool_call("get_task_draft", {"draftId": business_id(7)}, "read").tool_calls[0],
            ],
        )
    )
    app = app_with_model(settings, model, stub)
    async with app.router.lifespan_context(app), http_client(app) as client, asyncio.timeout(15):
        thread = await create_thread(client)
        app.state.services.business.http.event_hooks["response"].append(observe_response)
        running = asyncio.create_task(run(client, thread, "存一份草稿，再查看之前那份"))
        try:
            await writing.wait()
            assert (await steer(client, thread, "取件地点在北门")).status_code == 200
            expire.set()
            await expired.wait()
            assert not running.done()
            assert (await steer(client, thread, "改到南门")).status_code == 409
        finally:
            release.set()
        _, events = await running
        assert events[-1]["code"] == "AUTHENTICATION_REQUIRED"
        assert len(model.calls) == len(stub.drafts) == 1
        _, done = await run(client, thread, "看看刚才的结果", headers=auth_headers(sid="renewed"))
        assert finished(done)
        messages = model.calls[-1]
        assert sum(m.text.endswith("取件地点在北门") for m in messages) == 1
        assert not any("改到南门" in m.text for m in messages)
        results = {m.tool_call_id: m for m in messages if isinstance(m, ToolMessage)}
        assert results["create"].status == "success" and results["read"].status == "error"
        assert len(stub.drafts) == 1


async def test_steer_before_sync_question_survives_connection_and_process_restart(settings):
    model, entered, release = paused_model()
    model.enqueue(question_call())
    app = app_with_model(settings, model, BusinessStub())
    async with app.router.lifespan_context(app), http_client(app) as client, asyncio.timeout(20):
        thread = await create_thread(client)
        running = asyncio.create_task(run(client, thread, "找人", runId="current"))
        await entered.wait()
        try:
            text = (
                f"只考虑[小李](cb://user/{business_id(202)})和[小王](cb://user/{business_id(101)})"
            )
            body = text_input(text)
            response = await client.post(uri(thread, "steer"), json=body, headers=auth_headers())
            assert response.status_code == 200
            pending = (await thread_detail(client, thread))["timeline"]
            assert pending[-1]["content"] == text
        finally:
            release.set()
        _, events = await running
        assert events[-1]["outcome"]["type"] == "interrupt"
    model = ScriptedModel()
    app = app_with_model(settings, model, BusinessStub())
    async with app.router.lifespan_context(app), http_client(app) as client:
        _, done = await run(client, thread, resume=answer(events, "鼓楼"))
        assert finished(done), done
        assert sum(m.text.endswith(text) for m in model.calls[-1]) == 1
        timeline = (await thread_detail(client, thread))["timeline"]
        assert sum(item.get("content") == text for item in timeline) == 1


async def test_restart_before_first_inference_preserves_input_and_steer(settings, monkeypatch):
    model = ScriptedModel()
    app = app_with_model(settings, model, BusinessStub())
    entered = asyncio.Event()
    async with app.router.lifespan_context(app), http_client(app) as client, asyncio.timeout(15):
        thread = await create_thread(client)
        services = app.state.services
        read = services.threads.read_after

        async def pause(*args):
            entered.set()
            await asyncio.Event().wait()

        with monkeypatch.context() as patch:
            patch.setattr(services.threads, "read_after", pause)
            running = asyncio.create_task(run(client, thread, "找任务"))
            await entered.wait()
            assert (await steer(client, thread, "只看今晚")).status_code == 200
            listing = await client.get(f"{PREFIX}/threads", headers=auth_headers())
            assert listing.json()["data"]["items"][0]["title"] == "找任务"
            rows = await read(thread, 0)
            worker = services.runs.active[thread].task
            worker.cancel()
            with pytest.raises(asyncio.CancelledError):
                await worker
            _, events = await running
        assert events[0]["type"] == "RUN_STARTED" and not model.calls
        assert [row.message.text for row in rows] == ["找任务", "只看今晚"]
        assert not rows[0].message.response_metadata.get("steer")
        assert rows[1].message.response_metadata["steer"]

    app = app_with_model(settings, model, BusinessStub())
    async with app.router.lifespan_context(app), http_client(app) as client:
        detail = await thread_detail(client, thread)
        assert detail["canContinue"]
        assert [item["content"] for item in detail["timeline"]] == ["找任务", "只看今晚"]
        _, events = await proceed(client, thread)
        assert finished(events)
        ids = [row.message.id for row in rows]
        assert [m.id for m in model.calls[-1] if m.id in ids] == ids
        detail = await thread_detail(client, thread)
        assert not detail["canContinue"]
        assert [item["content"] for item in detail["timeline"]] == [
            "找任务",
            "只看今晚",
            "处理完成",
        ]


async def test_checkpoint_controls_input_replay_across_restart_and_cleanup_failure(
    settings, monkeypatch
):
    app = app_with_model(settings, ScriptedModel(), BusinessStub())
    async with app.router.lifespan_context(app), http_client(app) as client:
        thread = await create_thread(client)
        await run(client, thread, "找任务")
        queue = app.state.services.threads
        await queue.append(thread, HumanMessage(id="area", content="限仙林"))
        (uncommitted,) = await queue.read_after(thread, 0)
        # The process exits after reading the row, before the next graph checkpoint.
        assert uncommitted.message.id == "area"

    async def fail_cleanup(thread_id, offset):
        raise SQLAlchemyError("cleanup unavailable")

    model = ScriptedModel()
    app = app_with_model(settings, model, BusinessStub())
    async with app.router.lifespan_context(app), http_client(app) as client:
        services = app.state.services
        monkeypatch.setattr(services.threads, "delete_through", fail_cleanup)
        assert (await thread_detail(client, thread))["canContinue"]
        _, events = await proceed(client, thread)
        assert finished(events)
        snapshot = await services.graph.aget_state(graph_config(thread))
        previous, control = await services.threads.read_after(thread, 0)
        assert (
            previous == uncommitted and control.message.response_metadata["control"] == "continue"
        )
        assert snapshot.values["input_offset"] == control.sequence
        assert [m.id for m in snapshot.values["messages"]].count("area") == 1
        assert not (await thread_detail(client, thread))["canContinue"]
        await services.threads.append(thread, HumanMessage(id="time", content="只看周末"))
        (later,) = await services.threads.read_after(thread, control.sequence)
        users = [
            i["content"]
            for i in (await thread_detail(client, thread))["timeline"]
            if i.get("role") == "user"
        ]
        assert users == ["找任务", "限仙林", "只看周末"]

    model = ScriptedModel()
    app = app_with_model(settings, model, BusinessStub())
    async with app.router.lifespan_context(app), http_client(app) as client:
        services = app.state.services
        _, events = await run(client, thread, "按报酬排序")
        assert finished(events)
        history = await services.graph.aget_state(graph_config(thread))
        assert history.values["input_offset"] > later.sequence
        assert [
            m.text
            for m in history.values["messages"]
            if isinstance(m, HumanMessage) and not m.response_metadata.get("control")
        ] == ["找任务", "限仙林", "只看周末", "按报酬排序"]
        assert await services.threads.read_after(thread, 0) == []


async def test_restart_during_inference_preserves_unfinished_request(settings):
    model, entered, _ = paused_model(before_call=1)
    app = app_with_model(settings, model, BusinessStub())
    async with app.router.lifespan_context(app), http_client(app) as client, asyncio.timeout(15):
        thread = await create_thread(client)
        await run(client, thread, "最近有什么活动")
        running = asyncio.create_task(run(client, thread, "只看周末"))
        await entered.wait()
        worker = app.state.services.runs.active[thread].task
        worker.cancel()
        with pytest.raises(asyncio.CancelledError):
            await worker
        await running

    fresh = ScriptedModel()
    app = app_with_model(settings, fresh, BusinessStub())
    async with app.router.lifespan_context(app), http_client(app) as client:
        assert (await thread_detail(client, thread))["canContinue"]
        _, events = await proceed(client, thread)
        assert finished(events)
        assert sum(m.text.endswith("只看周末") for m in fresh.calls[-1]) == 1
        assert not (await thread_detail(client, thread))["canContinue"]


async def test_stop_during_final_answer_keeps_progress_and_partial_text_once(settings):
    blocks = [("commentary", "先看看草稿。"), ("final_answer", "有两条")]
    chunks = [
        AIMessageChunk(content=[{"type": "text", "index": i, **part}])
        for i, (phase, text) in enumerate(blocks)
        for part in ({"phase": phase, "text": ""}, {"text": text})
    ]
    model, entered, _ = paused_model(partial=chunks)
    app = app_with_model(settings, model, BusinessStub())
    async with app.router.lifespan_context(app), http_client(app) as client, asyncio.timeout(20):
        thread = await create_thread(client)
        running = asyncio.create_task(run(client, thread, "看看草稿"))
        await entered.wait()
        await asyncio.sleep(0.08)
        assert (await stop(client, thread)).status_code == 200
        _, events = await running
        assert events[-1]["code"] == "RUN_CANCELLED"
        detail = await thread_detail(client, thread)
        assert detail["canContinue"]
        rows = detail["timeline"][1:]
        assert [row["content"] for row in rows] == [text for _, text in blocks]
        assert [row["itemId"] for row in rows] == [
            "message:" + e["messageId"] for e in events if e["type"] == "TEXT_MESSAGE_START"
        ]
        _, done = await proceed(client, thread)
        assert finished(done)
        (partial,) = [m for m in model.calls[-1] if isinstance(m, AIMessage)]
        assert partial.content == [
            {"type": "text", "phase": phase, "text": text} for phase, text in blocks
        ]


async def test_stop_during_model_preserves_partial_reply_and_continue_uses_it(settings):
    model, entered, release = paused_model(partial="已找到三条")
    model.enqueue(AIMessage(content="其中一条合适"))
    app = app_with_model(settings, model, BusinessStub())
    async with app.router.lifespan_context(app), http_client(app) as client, asyncio.timeout(20):
        thread = await create_thread(client)
        running = asyncio.create_task(run(client, thread, "看一下", runId="current"))
        await entered.wait()
        await asyncio.sleep(0.08)
        assert not (await thread_detail(client, thread))["canContinue"]
        assert (await stop(client, thread)).status_code == 200
        assert (await thread_detail(client, thread))["canContinue"]
        _, events = await running
        assert events[-1]["code"] == "RUN_CANCELLED"
        assert (
            "".join(e["delta"] for e in events if e["type"] == "TEXT_MESSAGE_CONTENT")
            == "已找到三条"
        )
        assert [i["content"] for i in (await thread_detail(client, thread))["timeline"]] == [
            "看一下",
            "已找到三条",
        ]
        _, done = await proceed(client, thread)
        assert finished(done), done
        assert sum(m.text == "已找到三条" for m in model.calls[-1]) == 1
        assert "点击了继续" in str(model.calls[-1])
        detail = await thread_detail(client, thread)
        assert not detail["canContinue"]
        assert [i["content"] for i in detail["timeline"]] == [
            "看一下",
            "已找到三条",
            "其中一条合适",
        ]
        assert (await proceed(client, thread))[0].status_code == 409


async def disconnect_stream(app, thread, disconnected, *, after_text=False, delivered=None):
    """Send an ASGI disconnect while the model or business request is pending."""
    body = json.dumps({"threadId": thread, "runId": "current", **text_input("看一下")}).encode()
    headers = {"content-type": "application/json", **auth_headers()}
    scope = {
        "type": "http",
        "asgi": {"version": "3.0", "spec_version": "2.3"},
        "method": "POST",
        "path": f"{PREFIX}/threads/{thread}/runs/stream",
        "query_string": b"",
        "headers": [(k.lower().encode(), v.encode()) for k, v in headers.items()],
    }
    received = False

    async def receive():
        nonlocal received
        if not received:
            received = True
            return {"type": "http.request", "body": body}
        await disconnected.wait()
        if delivered:
            delivered.set()
        return {"type": "http.disconnect"}

    async def send(message):
        if after_text and b"TEXT_MESSAGE_CONTENT" in message.get("body", b""):
            disconnected.set()

    await app(scope, receive, send)


async def test_client_disconnect_keeps_text_already_sent(settings):
    model, _, release = paused_model(partial="已找到三条")
    model.enqueue(AIMessage(content="，位置都在仙林"))
    app = app_with_model(settings, model, BusinessStub())
    async with app.router.lifespan_context(app), http_client(app) as client, asyncio.timeout(15):
        thread = await create_thread(client)
        await disconnect_stream(app, thread, asyncio.Event(), after_text=True)
        try:
            detail = await thread_detail(client, thread)
            assert detail["executionState"] == "running" and detail["isInitiator"]
            execution = app.state.services.runs.active[thread].task
        finally:
            release.set()
        await asyncio.shield(execution)
        assert [i["content"] for i in (await thread_detail(client, thread))["timeline"]] == [
            "看一下",
            "已找到三条，位置都在仙林",
        ]
        _, events = await run(client, thread, "还有吗")
        assert finished(events), events
        assert sum(m.text == "已找到三条，位置都在仙林" for m in model.calls[-1]) == 1


async def test_client_disconnect_does_not_cancel_submitted_draft_write(settings):
    from scripted import task_fields

    sent, release = asyncio.Event(), asyncio.Event()

    class Waiting(BusinessStub):
        async def respond(self, request):
            result = await super().respond(request)
            if request.method == "POST":
                sent.set()
                await release.wait()
            return result

    model, stub = ScriptedModel(), Waiting()
    args = task_fields()
    model.enqueue(tool_call("create_task_draft", args, "save"))
    app = app_with_model(settings, model, stub)
    async with app.router.lifespan_context(app), http_client(app) as client, asyncio.timeout(15):
        thread = await create_thread(client)
        delivered = asyncio.Event()
        running = asyncio.create_task(disconnect_stream(app, thread, sent, delivered=delivered))
        try:
            await delivered.wait()
            await running
            execution = app.state.services.runs.active[thread].task
            conflict, _ = await proceed(client, thread)
            assert conflict.status_code == 409 and conflict.json()["code"] == "RUN_ALREADY_ACTIVE"
        finally:
            release.set()
        await asyncio.shield(execution)
        history = (await thread_detail(client, thread))["timeline"]
        (saved,) = [i for i in history if i["kind"] == "tool_result" and i["toolCallId"] == "save"]
        assert json.loads(saved["content"])["id"] == business_id(100)
        _, events = await run(client, thread, "还有吗")
        assert finished(events), events
        assert sum(method == "POST" for method, *_ in stub.calls) == 1


async def test_stop_sync_question_closes_only_its_own_run(agent):
    client, model, stub = agent
    thread = await create_thread(client)
    model.enqueue(question_call())
    _, events = await run(client, thread, "撤回申请", runId="current")
    key = events[-1]["outcome"]["interrupts"][0]["metadata"]["questionId"]
    assert (await steer(client, thread, "补充")).json()["code"] == "INTERRUPT_PENDING"
    assert (await proceed(client, thread))[0].status_code == 409
    model.calls.clear()
    assert (await stop(client, thread)).status_code == 200
    assert not model.calls
    detail = await thread_detail(client, thread)
    assert not detail["pendingInterrupts"]
    (card,) = [m for m in detail["timeline"] if m["kind"] == "question"]
    assert card["question"]["questionId"] == key and card["status"] == "cancelled"
    assert (await run(client, thread, resume=answer(events, "选第一条")))[0].status_code == 409
    _, done = await proceed(client, thread)
    assert finished(done), done
    assert not stub.calls
    assert any(isinstance(m, ToolMessage) and m.status == "error" for m in model.calls[-1])


@pytest.mark.parametrize("pause_write", [True, False])
async def test_stop_retains_previous_or_in_flight_draft_without_replaying_it(
    settings, pause_write, stop_requested
):
    from scripted import task_fields

    entered, release = asyncio.Event(), asyncio.Event()

    class Waiting(BusinessStub):
        async def respond(self, request):
            result = await super().respond(request)
            if (request.method == "POST") == pause_write:
                entered.set()
                await release.wait()
            return result

    model, stub = ScriptedModel(), Waiting()
    model.enqueue(tool_call("create_task_draft", task_fields(), "save"))
    if not pause_write:
        model.enqueue(tool_call("get_task_detail", {"taskId": business_id(69)}, "read"))
    app = app_with_model(settings, model, stub)
    async with app.router.lifespan_context(app), http_client(app) as client, asyncio.timeout(20):
        thread = await create_thread(client)
        running = asyncio.create_task(run(client, thread, "先保存再查查", runId="current"))
        await entered.wait()
        model.calls.clear()
        try:
            stopping = asyncio.create_task(stop(client, thread))
            await stop_requested.wait()
            assert not stopping.done()
            assert (await steer(client, thread, "追加")).json()["code"] == "BUSINESS_CONFLICT"
        finally:
            release.set()
        assert (await stopping).json()["data"] == {"cancelled": True}
        _, events = await running
        assert events[-1]["code"] == "RUN_CANCELLED"
        assert not model.calls
        history = (await thread_detail(client, thread))["timeline"]
        (saved,) = [i for i in history if i["kind"] == "tool_result" and i["toolCallId"] == "save"]
        assert json.loads(saved["content"])["id"] == business_id(100)
        _, done = await proceed(client, thread)
        assert finished(done), done
        assert len(stub.drafts) == 1
        assert sum(method == "POST" for method, *_ in stub.calls) == 1
        prior = [m for m in model.calls[-1] if isinstance(m, ToolMessage)]
        assert any(m.tool_call_id == "save" and business_id(100) in m.text for m in prior)
        assert [m.tool_call_id for m in prior] == (["save"] if pause_write else ["save", "read"])


async def test_steer_followed_by_stop_preserves_order_before_the_next_request(settings):
    model, entered, release = paused_model()
    app = app_with_model(settings, model, BusinessStub())
    async with app.router.lifespan_context(app), http_client(app) as client, asyncio.timeout(20):
        thread = await create_thread(client)
        running = asyncio.create_task(run(client, thread, "查找任务", runId="current"))
        await entered.wait()
        assert (await steer(client, thread, "只看今晚")).status_code == 200
        assert (await stop(client, thread)).status_code == 200
        _, stopped = await running
        assert stopped[-1]["code"] == "RUN_CANCELLED"
        release.set()
        _, next_run = await run(client, thread, "改成明天上午")
        assert finished(next_run)
        messages = [
            m.text.split("\n", 1)[-1]
            for m in model.calls[-1]
            if isinstance(m, HumanMessage) and m.response_metadata.get("createdAt")
        ]
        assert messages == ["查找任务", "只看今晚", "改成明天上午"]
        detail = await thread_detail(client, thread)
        assert detail["title"] == "查找任务"
        assert [m["content"] for m in detail["timeline"] if m.get("role") == "user"] == messages


@pytest.mark.parametrize("mixed", [False, True])
async def test_stop_abandons_all_waiting_calls_after_restart(settings, mixed):
    model, stub = ScriptedModel(), BusinessStub()
    calls = [tool_call("publish_task", task_fields(), "publish")]
    if mixed:
        calls += [
            question_call("where"),
            tool_call("cancel_task", {"taskId": business_id(69)}, "cancel"),
            tool_call("get_task_detail", {"taskId": business_id(69)}, "read"),
        ]
    model.enqueue(AIMessage(content="", tool_calls=[c.tool_calls[0] for c in calls]))
    app = app_with_model(settings, model, stub)
    async with app.router.lifespan_context(app), http_client(app) as client:
        thread = await create_thread(client)
        _, events = await run(client, thread, "处理任务", runId="current")
        assert events[-1]["outcome"]["type"] == "interrupt"
    app = app_with_model(settings, model, stub)
    async with app.router.lifespan_context(app), http_client(app) as client:
        pending = (await thread_detail(client, thread))["pendingInterrupts"]
        assert len(pending) == (3 if mixed else 1)
        assert all("runId" not in item for item in pending)
        assert (await stop(client, thread)).json()["data"]["cancelled"] is True
        assert (await stop(client, thread)).json()["data"]["cancelled"] is False
        assert len(model.calls) == 1
        detail = await thread_detail(client, thread)
        assert not detail["pendingInterrupts"]
        assert all(item["kind"] != "decision" for item in detail["timeline"])
        if mixed:
            (card,) = [i for i in detail["timeline"] if i["kind"] == "question"]
            assert card["status"] == "cancelled" and not card["replyId"]
        assert (await run(client, thread, resume=answer(events, {"type": "approve"})))[
            0
        ].status_code == 409
        _, done = await proceed(client, thread)
        assert finished(done)
        assert len(model.calls) == 2
        assert all(method == "GET" for method, *_ in stub.calls)
        results = [m for m in model.calls[-1] if isinstance(m, ToolMessage)]
        assert Counter(m.tool_call_id for m in results) == Counter(
            c.tool_calls[0]["id"] for c in calls
        )
        for m in results:
            if m.tool_call_id == "read":
                assert m.status == "success" and json.loads(m.text)["id"] == business_id(69)
            else:
                assert m.status == "error" and "停止" in m.text


async def test_stop_persists_cancelled_calls_before_clearing_the_checkpoint(settings, monkeypatch):
    model, stub = ScriptedModel(), BusinessStub()
    app = app_with_model(settings, model, stub)
    async with app.router.lifespan_context(app), http_client(app) as client:
        thread = await create_thread(client)
        model.enqueue(tool_call("cancel_task", {"taskId": business_id(69)}, "cancel"))
        _, panel = await run(client, thread, "取消任务")
        assert panel[-1]["outcome"]["type"] == "interrupt"
        graph = app.state.services.graph
        update = graph.aupdate_state

        async def fail_after_end(*args, **kwargs):
            result = await update(*args, **kwargs)
            if kwargs.get("as_node") == END:
                raise SQLAlchemyError("connection lost after commit")
            return result

        monkeypatch.setattr(graph, "aupdate_state", fail_after_end)
        assert (await stop(client, thread)).status_code == 500

    app = app_with_model(settings, model, stub)
    async with app.router.lifespan_context(app), http_client(app) as client:
        _, events = await proceed(client, thread)
        assert finished(events) and [c[:2] for c in stub.calls] == [
            ("GET", f"/tasks/{business_id(69)}")
        ]
        (result,) = [m for m in model.calls[-1] if isinstance(m, ToolMessage)]
        assert result.tool_call_id == "cancel" and "已取消" in result.text


async def test_message_rejects_only_pending_approvals_and_skips_questions(agent):
    client, model, stub = agent
    calls = [
        tool_call("publish_task", task_fields(), "publish"),
        tool_call("cancel_task", {"taskId": business_id(69)}, "cancel"),
        question_call("where"),
        tool_call("delete_task_draft", {"draftId": business_id(100), "draftVersion": 1}, "delete"),
    ]
    stub.save(business_id(100), task_fields())
    model.enqueue(AIMessage(content="", tool_calls=[c.tool_calls[0] for c in calls]))
    thread = await create_thread(client)
    _, first = await run(client, thread, "帮我处理这些任务")
    _, partial = await run(client, thread, resume=answer(first, {"type": "approve"}))
    assert len(partial[-1]["outcome"]["interrupts"]) == 3
    before = await thread_detail(client, thread)
    assert len(stub.publish_requests) == 1
    stub.calls.clear()
    assert (await run(client, thread, "  "))[0].status_code == 400
    assert (await thread_detail(client, thread))["pendingInterrupts"] == before["pendingInterrupts"]

    text = "其他的先不动，看看我的余额"
    _, events = await run(client, thread, text, headers=auth_headers(sid="new-login"))
    assert finished(events), events
    assert not stub.calls and business_id(100) in stub.drafts
    messages = model.calls[-1]
    results = {m.tool_call_id: json.loads(m.text) for m in messages if isinstance(m, ToolMessage)}
    assert results["where"] == {"skipped": True}
    assert results["cancel"]["code"] == results["delete"]["code"] == "REJECTED"
    assert messages[-1].text.endswith(text)
    assert sum(m.text.endswith(text) for m in messages) == 1

    detail = await thread_detail(client, thread)
    assert not detail["pendingInterrupts"]
    rows = detail["timeline"]
    decisions = {row["toolCallId"]: row for row in rows if row["kind"] == "decision"}
    assert {key: row["decision"] for key, row in decisions.items()} == {
        "publish": "approve",
        "cancel": "reject",
        "delete": "reject",
    }
    assert decisions["cancel"]["approval"]["target"]["taskId"] == business_id(69)
    assert decisions["delete"]["approval"]["target"]["draftId"] == business_id(100)
    (message,) = [row for row in rows if row.get("content") == text]
    assert message["turnStartedAt"] == before["turnStartedAt"]
    assert all(rows.index(row) < rows.index(message) for row in decisions.values())


async def test_stop_after_partial_approval_keeps_completed_write(agent):
    client, model, stub = agent
    model.enqueue(
        AIMessage(
            content="",
            tool_calls=[
                tool_call("publish_task", task_fields(), "publish").tool_calls[0],
                question_call("question").tool_calls[0],
            ],
        )
    )
    thread = await create_thread(client)
    _, start = await run(client, thread, "发布任务", runId="current")
    blocked, _ = await proceed(client, thread)
    assert blocked.status_code == 409 and blocked.json()["code"] == "INTERRUPT_PENDING"
    assert len((await thread_detail(client, thread))["pendingInterrupts"]) == 2
    assert not stub.publish_requests
    _, response = await run(
        client, thread, resume=answer(start, {"type": "approve"}), runId="partial"
    )
    assert response[-1]["outcome"]["type"] == "interrupt"
    (left,) = (await thread_detail(client, thread))["pendingInterrupts"]
    assert left["reason"] == "ask_user"
    stopped = await stop(client, thread)
    assert stopped.json()["data"]["cancelled"] is True
    detail = await thread_detail(client, thread)
    assert not detail["pendingInterrupts"]
    (decision,) = [item for item in detail["timeline"] if item["kind"] == "decision"]
    assert decision["decision"] == "approve"
    _, done = await proceed(client, thread)
    assert finished(done)
    assert len(stub.publish_requests) == 1
    (receipt,) = [
        m for m in model.calls[-1] if isinstance(m, ToolMessage) and m.tool_call_id == "publish"
    ]
    assert receipt.status == "success"


@pytest.mark.parametrize("scenario", ["continue", "new", "waiting", "approved"])
async def test_restart_closes_only_tools_without_a_result_or_interrupt(settings, scenario):
    sent = asyncio.Event()

    class LostResponse(BusinessStub):
        async def respond(self, request):
            response = await super().respond(request)
            if request.method == "POST":
                sent.set()
                await asyncio.Event().wait()
            return response

    model, stub = ScriptedModel(), LostResponse()
    read = tool_call("get_task_detail", {"taskId": business_id(69)}, "read")
    draft = tool_call("create_task_draft", {"title": "取件"}, "draft")
    publish = tool_call("publish_task", task_fields(), "publish")
    calls = [read, draft]
    if scenario == "waiting":
        calls.insert(0, publish)
    elif scenario == "approved":
        stub.save(business_id(100), task_fields())
        publish = tool_call(
            "publish_task_draft",
            {"draftId": business_id(100), "draftVersion": 1, **task_fields()},
            "publish",
        )
        calls = [publish, read, question_call("where")]
    model.enqueue(AIMessage(content="", tool_calls=[c.tool_calls[0] for c in calls]))
    app = app_with_model(settings, model, stub)
    async with app.router.lifespan_context(app), http_client(app) as client, asyncio.timeout(15):
        thread = await create_thread(client)
        if scenario == "approved":
            _, prompt = await run(client, thread, "发布并核对任务")
            entry = next(
                i for i in prompt[-1]["outcome"]["interrupts"] if i["reason"] == "tool_approval"
            )
            reply = {
                "interruptId": entry["id"],
                "status": "resolved",
                "payload": {"type": "approve"},
            }
            submitting = asyncio.create_task(run(client, thread, resume=[reply]))
        else:
            submitting = asyncio.create_task(run(client, thread, "保存并核对任务"))
        await sent.wait()
        assert (await steer(client, thread, "在北门")).status_code == 200
        services = app.state.services
        while True:
            snapshot = await services.graph.aget_state(graph_config(thread))
            if any(
                isinstance(m, ToolMessage) and m.tool_call_id == "read"
                for m in snapshot.values.get("messages", [])
            ) and (scenario != "waiting" or snapshot.interrupts):
                break
            await asyncio.sleep(0.01)
        # Lose the worker without invoking Stop or the run's normal error handler.
        worker = services.runs.active[thread].task
        worker.cancel()
        with pytest.raises(asyncio.CancelledError):
            await worker
        await submitting

    model, fresh = ScriptedModel(), BusinessStub()
    app = app_with_model(settings, model, fresh)
    async with app.router.lifespan_context(app), http_client(app) as client:
        detail = await thread_detail(client, thread)
        assert detail["canContinue"] == (scenario in {"continue", "new"})
        if scenario in {"waiting", "approved"}:
            (pending,) = detail["pendingInterrupts"]
            assert pending["reason"] == ("ask_user" if scenario == "approved" else "tool_approval")
            payload = "明天" if scenario == "approved" else {"type": "reject"}
            reply = {
                "interruptId": pending["interruptId"],
                "status": "resolved",
                "payload": payload,
            }
            _, done = await run(client, thread, resume=[reply])
        elif scenario == "continue":
            _, done = await proceed(client, thread)
        else:
            _, done = await run(client, thread, "结果如何")
        assert finished(done) and not fresh.calls
        (messages,) = model.calls
        assert sum("在北门" in m.text for m in messages) == 1
        results = [m for m in messages if isinstance(m, ToolMessage)]
        assert Counter(m.tool_call_id for m in results) == Counter(
            c.tool_calls[0]["id"] for c in calls
        )
        assert next(m for m in results if m.tool_call_id == "read").status == "success"
        lost_id = "publish" if scenario == "approved" else "draft"
        lost = next(m for m in results if m.tool_call_id == lost_id)
        assert lost.status == "error" and json.loads(lost.text)["outcome"] == "unknown"
        if scenario == "approved":
            assert lost.response_metadata["decision"] == "approve"
            assert lost.response_metadata["approval"]["target"] == {
                "type": "draft",
                "draftId": business_id(100),
                "label": "代取快递",
            }
        detail = await thread_detail(client, thread)
        assert detail["executionState"] == "idle"
        assert [m.get("content") for m in detail["timeline"]].count("在北门") == 1
