"""HTTP and SSE handoff at execution, interrupt and Stop boundaries."""

import asyncio
import json
from uuid import uuid4

import pytest
from langchain_core.messages import AIMessage, HumanMessage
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
from support import auth_headers, business_id

from campusbridge_agent.harness.control import RunControl


async def test_answering_window_owns_execution_until_the_next_handoff(settings):
    model, entered, release = paused_model(before_call=1)
    model.enqueue(question_call())
    app = app_with_model(settings, model, BusinessStub())
    async with app.router.lifespan_context(app), http_client(app) as client, asyncio.timeout(15):
        thread = await create_thread(client)
        base = f"{PREFIX}/threads/{thread}"
        _, question = await run(client, thread, "帮我看下")
        waiting = await thread_detail(client, thread)
        assert waiting["executionState"] == "waiting" and not waiting["isInitiator"]
        owner = {**auth_headers(), "X-Window-Id": str(uuid4())}
        running = asyncio.create_task(
            run(client, thread, resume=answer(question, "鼓楼"), headers=owner)
        )
        try:
            await entered.wait()
            control = (await client.get(base, headers=owner)).json()["data"]
            assert control["executionState"] == "running" and control["isInitiator"]
            assert not control["pendingInterrupts"]
            viewer = (
                await client.get(base, headers={"Authorization": owner["Authorization"]})
            ).json()["data"]
            assert not viewer["isInitiator"] and viewer["timeline"] == control["timeline"]
            body = {"messages": [{"id": "msg", "role": "user", "content": "周五"}]}
            for other in (
                auth_headers(),
                {**auth_headers(sid="other-session"), "X-Window-Id": owner["X-Window-Id"]},
            ):
                detail = (await client.get(base, headers=other)).json()["data"]
                assert detail["executionState"] == "running" and not detail["isInitiator"]
                assert detail["timeline"] == control["timeline"]
                for action, payload in (("steer", body), ("stop", None)):
                    response = await client.post(f"{base}/{action}", headers=other, json=payload)
                    assert (
                        response.status_code == 409
                        and response.json()["code"] == "RUN_ALREADY_ACTIVE"
                    )
            steered = await client.post(f"{base}/steer", headers=owner, json=body)
            assert set(steered.json()["data"]) == {"messageId"}
        finally:
            release.set()
        _, events = await running
        assert finished(events)
        assert any(m.text.endswith("周五") for m in model.calls[-1])
        done = await thread_detail(client, thread)
        assert done["executionState"] == "idle" and not done["isInitiator"]


@pytest.mark.parametrize("action", ["answer", "message", "stop"])
async def test_terminal_event_releases_thread_before_sse_closes(settings, action):
    model = ScriptedModel()
    if action != "message":
        model.enqueue(question_call())
    app = app_with_model(settings, model, BusinessStub())
    async with app.router.lifespan_context(app), http_client(app) as client, asyncio.timeout(15):
        thread = await create_thread(client)
        responses = []

        async def observe(scope, receive, send):
            async def on_send(event):
                await send(event)
                line = event.get("body", b"")
                if b'"RUN_FINISHED"' not in line:
                    return
                if action == "stop":
                    response = await client.post(
                        f"{PREFIX}/threads/{thread}/stop", headers=auth_headers()
                    )
                    assert response.json()["data"] == {"cancelled": True}
                elif action == "answer":
                    terminal = json.loads(line.removeprefix(b"data: "))
                    response, _ = await run(client, thread, resume=answer([terminal], "鼓楼"))
                else:
                    response, _ = await run(client, thread, "还有吗")
                responses.append(response.status_code)

            await app(scope, receive, on_send)

        async with http_client(observe) as subscriber:
            await run(subscriber, thread, "看看")
        assert responses == [200]
        assert (await thread_detail(client, thread))["executionState"] == "idle"


@pytest.mark.parametrize("operation", ["touch", "delete_through"])
@pytest.mark.parametrize("waiting", [True, False])
async def test_stop_during_handoff_releases_thread(
    settings, monkeypatch, stop_requested, operation, waiting
):
    model = ScriptedModel()
    if waiting:
        model.enqueue(question_call())
    app = app_with_model(settings, model, BusinessStub())
    entered, release = asyncio.Event(), asyncio.Event()
    async with app.router.lifespan_context(app), http_client(app) as client, asyncio.timeout(15):
        thread = await create_thread(client)
        services = app.state.services
        await services.threads.append(thread, HumanMessage(id="location", content="鼓楼"))
        original = getattr(services.threads, operation)

        async def pause(*args):
            entered.set()
            await release.wait()
            await original(*args)

        monkeypatch.setattr(services.threads, operation, pause)
        running = asyncio.create_task(run(client, thread, "发个问题"))
        try:
            await entered.wait()
            stopping = asyncio.create_task(
                client.post(f"{PREFIX}/threads/{thread}/stop", headers=auth_headers())
            )
            await stop_requested.wait()
            assert not stopping.done()
        finally:
            release.set()
        assert (await stopping).json()["data"] == {"cancelled": True}
        _, events = await running
        assert events[-1]["code"] == "RUN_CANCELLED"
        assert not any(e["type"] == "RUN_FINISHED" for e in events)
        detail = await thread_detail(client, thread)
        assert detail["executionState"] == "idle" and not detail["pendingInterrupts"]
        _, events = await run(client, thread, forwardedProps={"continue": True})
        assert finished(events)


async def test_stop_before_tool_entry_skips_the_call_and_next_inference(
    settings, monkeypatch, stop_requested
):
    entered, release = asyncio.Event(), asyncio.Event()
    original = RunControl.awrap_tool_call

    async def pause(self, request, handler):
        entered.set()
        await release.wait()
        return await original(self, request, handler)

    monkeypatch.setattr(RunControl, "awrap_tool_call", pause)
    model, stub = ScriptedModel(), BusinessStub()
    model.enqueue(tool_call("create_task_draft", task_fields(), "create"))
    app = app_with_model(settings, model, stub)
    async with app.router.lifespan_context(app), http_client(app) as client, asyncio.timeout(15):
        thread = await create_thread(client)
        running = asyncio.create_task(run(client, thread, "存为草稿"))
        try:
            await entered.wait()
            stopping = asyncio.create_task(
                client.post(f"{PREFIX}/threads/{thread}/stop", headers=auth_headers())
            )
            await stop_requested.wait()
        finally:
            release.set()
        assert (await stopping).json()["data"]["cancelled"]
        _, events = await running
        assert events[-1]["code"] == "RUN_CANCELLED"
        assert not stub.calls and len(model.calls) == 1
        detail = await thread_detail(client, thread)
        (item,) = [i for i in detail["timeline"] if i["kind"] == "tool_result"]
        assert item["toolCallId"] == "create" and item["status"] == "error"
        _, events = await run(client, thread, forwardedProps={"continue": True})
        assert finished(events) and not stub.calls


async def test_stop_waits_for_every_started_tool_and_streams_actual_results(
    settings, stop_requested
):
    started = {method: asyncio.Event() for method in ("POST", "GET")}
    release = {method: asyncio.Event() for method in started}

    class Parallel(BusinessStub):
        async def respond(self, request):
            started[request.method].set()
            await release[request.method].wait()
            return await super().respond(request)

    model = ScriptedModel()
    model.enqueue(
        AIMessage(
            content="",
            tool_calls=[
                tool_call("create_task_draft", task_fields(), "draft").tool_calls[0],
                tool_call("get_task_detail", {"taskId": business_id(69)}, "query").tool_calls[0],
            ],
        )
    )
    app = app_with_model(settings, model, Parallel())
    async with app.router.lifespan_context(app), http_client(app) as client, asyncio.timeout(15):
        thread = await create_thread(client)
        running = asyncio.create_task(run(client, thread, "保存草稿并查看任务"))
        try:
            await asyncio.gather(*(ready.wait() for ready in started.values()))
            stopping = asyncio.create_task(
                client.post(f"{PREFIX}/threads/{thread}/stop", headers=auth_headers())
            )
            await stop_requested.wait()
            release["POST"].set()
            assert not stopping.done()
        finally:
            for gate in release.values():
                gate.set()
        assert (await stopping).json()["data"]["cancelled"]
        _, events = await running
        assert events[-1]["code"] == "RUN_CANCELLED"
        assert sorted(e["toolCallId"] for e in events if e["type"] == "TOOL_CALL_RESULT") == [
            "draft",
            "query",
        ]
        assert len(model.calls) == 1
        detail = await thread_detail(client, thread)
        receipts = [i for i in detail["timeline"] if i["kind"] == "tool_result"]
        assert sorted(i["toolCallId"] for i in receipts) == ["draft", "query"]
        assert all(i["status"] == "success" for i in receipts)


@pytest.mark.parametrize("kind", ["question", "approval"])
async def test_another_session_can_stop_remaining_interrupts_after_partial_reply(agent, kind):
    client, model, stub = agent
    calls = [question_call("campus"), question_call("time")]
    if kind == "approval":
        calls = [
            tool_call("publish_task", task_fields(), "publish"),
            tool_call("cancel_task", {"taskId": business_id(69)}, "cancel"),
        ]
    model.enqueue(AIMessage(content="", tool_calls=[item.tool_calls[0] for item in calls]))
    thread = await create_thread(client)
    _, start = await run(client, thread, "两件事", runId="first")
    payload = "鼓楼" if kind == "question" else {"type": "reject"}
    _, events = await run(client, thread, resume=answer(start, payload), runId="second")
    assert events[-1]["runId"] == "second"
    (remaining,) = events[-1]["outcome"]["interrupts"]
    detail = await thread_detail(client, thread)
    assert detail["executionState"] == "waiting"
    (pending,) = detail["pendingInterrupts"]
    assert pending["interruptId"] == remaining["id"]
    response = await client.post(
        f"{PREFIX}/threads/{thread}/stop",
        headers={**auth_headers(sid="new-login"), "X-Window-Id": str(uuid4())},
    )
    assert response.json()["data"] == {"cancelled": True}
    assert len(model.calls) == 1 and not stub.calls
    _, continued = await run(client, thread, forwardedProps={"continue": True})
    assert finished(continued)
    assert not (await thread_detail(client, thread))["pendingInterrupts"]
