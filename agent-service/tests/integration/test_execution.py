"""HTTP and SSE handoff at execution, interrupt and Stop boundaries."""

import asyncio
import json
from uuid import uuid4

import pytest
from langchain_core.messages import AIMessage, HumanMessage
from langgraph.checkpoint.serde.types import ERROR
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
from campusbridge_agent.harness.state import graph_config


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
            if waiting:
                assert not stopping.done()
            else:
                assert (await stopping).json()["data"] == {"cancelled": False}
                if operation == "touch":
                    late = await client.post(
                        f"{PREFIX}/threads/{thread}/steer",
                        json={"messages": [{"id": "late", "role": "user", "content": "再看看"}]},
                        headers=auth_headers(),
                    )
                    assert late.status_code == 409 and late.json()["code"] == "BUSINESS_CONFLICT"
        finally:
            release.set()
        assert (await stopping).json()["data"] == {"cancelled": waiting}
        _, events = await running
        detail = await thread_detail(client, thread)
        assert detail["executionState"] == "idle" and not detail["pendingInterrupts"]
        assert detail["canContinue"] is waiting
        response, resumed = await run(client, thread, forwardedProps={"continue": True})
        if waiting:
            assert events[-1]["code"] == "RUN_CANCELLED"
            assert not any(e["type"] == "RUN_FINISHED" for e in events)
            assert finished(resumed)
        else:
            assert finished(events) and not any(e["type"] == "RUN_ERROR" for e in events)
            assert response.status_code == 409


async def test_stop_while_checking_last_input_wins(settings, monkeypatch, stop_requested):
    app = app_with_model(settings, ScriptedModel(), BusinessStub())
    entered, release = asyncio.Event(), asyncio.Event()
    async with app.router.lifespan_context(app), http_client(app) as client, asyncio.timeout(15):
        thread = await create_thread(client)
        threads = app.state.services.threads
        has_after = threads.has_after

        async def pause(*args):
            pending = await has_after(*args)
            entered.set()
            await release.wait()
            return pending

        monkeypatch.setattr(threads, "has_after", pause)
        running = asyncio.create_task(run(client, thread, "查通知"))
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
        assert (await thread_detail(client, thread))["canContinue"]


@pytest.mark.parametrize(
    "operation", ["sdk_read", "index_read", "touch", "memory", "delete_through"]
)
async def test_cleanup_failure_preserves_success(agent, monkeypatch, operation):
    client, model, _ = agent
    services = client._transport.app.state.services
    thread = await create_thread(client)
    await services.threads.append(thread, HumanMessage(id="location", content="鼓楼"))
    failed = False

    async def fail(*args, **kwargs):
        nonlocal failed
        failed = True
        raise TimeoutError("internal cleanup")

    with monkeypatch.context() as patch:
        if operation in {"sdk_read", "index_read"}:
            read = services.graph.aget_state
            final_reads = 0

            async def fail_final_read(*args, **kwargs):
                nonlocal final_reads
                if model.calls:
                    final_reads += 1
                    if final_reads == (1 if operation == "sdk_read" else 2):
                        await fail()
                return await read(*args, **kwargs)

            patch.setattr(services.graph, "aget_state", fail_final_read)
        elif operation == "memory":
            patch.setattr(services.runs, "on_finish", fail)
        else:
            patch.setattr(services.threads, operation, fail)
        _, events = await run(client, thread, "查通知")
    assert failed and finished(events)
    assert not any(e["type"] == "RUN_ERROR" for e in events)
    detail = await thread_detail(client, thread)
    assert not detail["canContinue"]
    assert [i["content"] for i in detail["timeline"]] == ["鼓楼", "查通知", "处理完成"]


async def test_queue_failure_rejects_request_before_stream_starts(agent, monkeypatch):
    client, model, _ = agent
    thread = await create_thread(client)
    services = client._transport.app.state.services

    async def fail(*args):
        raise TimeoutError("queue unavailable")

    with monkeypatch.context() as patch:
        patch.setattr(services.threads, "append", fail)
        response, events = await run(client, thread, "去哪里自习")
    assert response.status_code == 500 and response.json()["code"] == "INTERNAL_ERROR"
    assert not events and not model.calls
    detail = await thread_detail(client, thread)
    assert detail["executionState"] == "idle" and not detail["canContinue"]
    assert detail["timeline"] == []


async def test_first_checkpoint_failure_preserves_the_accepted_request(agent, monkeypatch):
    client, model, _ = agent
    thread = await create_thread(client)
    await run(client, thread, "上次的问题")
    services = client._transport.app.state.services
    saver = services.graph.checkpointer

    async def fail(*args, **kwargs):
        raise TimeoutError("checkpoint unavailable")

    with monkeypatch.context() as patch:
        patch.setattr(saver, "aput", fail)
        _, events = await run(client, thread, "去哪自习")
    assert events[0]["type"] == "RUN_STARTED" and events[-1]["code"] == "AGENT_RUN_FAILED"
    assert len(model.calls) == 1
    detail = await thread_detail(client, thread)
    assert detail["canContinue"]
    assert [item["content"] for item in detail["timeline"]] == [
        "上次的问题",
        "处理完成",
        "去哪自习",
    ]
    _, resumed = await run(client, thread, forwardedProps={"continue": True})
    assert finished(resumed)
    assert sum(m.text.endswith("去哪自习") for m in model.calls[-1]) == 1


@pytest.mark.parametrize("operation", ["error_write", "touch"])
async def test_stop_after_model_failure_keeps_original_error(agent, monkeypatch, operation):
    client, model, _ = agent
    thread = await create_thread(client)
    services = client._transport.app.state.services
    entered, release = asyncio.Event(), asyncio.Event()

    def fail(*args):
        raise TimeoutError("provider unavailable")

    monkeypatch.setattr(type(model), "_next", fail)
    if operation == "error_write":
        saver = services.graph.checkpointer
        write = saver.aput_writes

        async def pause_error(config, writes, *args, **kwargs):
            if any(channel == ERROR for channel, _ in writes):
                entered.set()
                await release.wait()
            return await write(config, writes, *args, **kwargs)

        monkeypatch.setattr(saver, "aput_writes", pause_error)
    else:
        touch = services.threads.touch

        async def pause_index(*args):
            entered.set()
            await release.wait()
            await touch(*args)

        monkeypatch.setattr(services.threads, "touch", pause_index)
    async with asyncio.timeout(15):
        running = asyncio.create_task(run(client, thread, "看任务"))
        try:
            await entered.wait()
            late = await client.post(
                f"{PREFIX}/threads/{thread}/steer",
                json={"messages": [{"id": "late", "role": "user", "content": "再看看"}]},
                headers=auth_headers(),
            )
            assert late.status_code == 409 and late.json()["code"] == "BUSINESS_CONFLICT"
            stopped = await client.post(f"{PREFIX}/threads/{thread}/stop", headers=auth_headers())
            assert stopped.json()["data"] == {"cancelled": False}
        finally:
            release.set()
        _, events = await running
    assert events[-1]["code"] == "AGENT_RUN_FAILED"
    assert (await thread_detail(client, thread))["canContinue"]


@pytest.mark.parametrize("stale", [False, True])
async def test_failure_before_completion_is_saved_keeps_turn_unfinished(
    settings, monkeypatch, stale
):
    original = RunControl.aafter_model
    reached_cutoff = False

    async def fail_before_save(self, state, runtime):
        nonlocal reached_cutoff
        update = await original(self, state, runtime)
        if update and update.get("unfinished") is False and previous is not None:
            reached_cutoff = True
            raise TimeoutError("completion not saved")
        return update

    previous = None
    monkeypatch.setattr(RunControl, "aafter_model", fail_before_save)
    app = app_with_model(settings, ScriptedModel(), BusinessStub())
    async with app.router.lifespan_context(app), http_client(app) as client:
        thread = await create_thread(client)
        await run(client, thread, "上次的问题")
        graph = app.state.services.graph
        read = graph.aget_state
        previous = await read(graph_config(thread))

        async def read_checkpoint(*args, **kwargs):
            if stale and reached_cutoff:
                return previous
            return await read(*args, **kwargs)

        with monkeypatch.context() as patch:
            patch.setattr(graph, "aget_state", read_checkpoint)
            _, events = await run(client, thread, "查通知")
        assert reached_cutoff and events[-1]["code"] == "AGENT_RUN_FAILED"
        detail = await thread_detail(client, thread)
        assert detail["canContinue"]
        assert "durationMs" not in detail["timeline"][-1]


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
    assert len(model.calls) == 1
    assert [call[:2] for call in stub.calls] == (
        [("GET", f"/tasks/{business_id(69)}")] if kind == "approval" else []
    )
    _, continued = await run(client, thread, forwardedProps={"continue": True})
    assert finished(continued)
    assert not (await thread_detail(client, thread))["pendingInterrupts"]
