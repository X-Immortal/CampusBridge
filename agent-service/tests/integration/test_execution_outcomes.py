from dataclasses import replace
from unittest.mock import AsyncMock

import httpx2
import pytest
from langchain_core.messages import AIMessage, ToolMessage
from scripted import (
    PREFIX,
    BusinessStub,
    ScriptedModel,
    app_with_model,
    approval,
    create_thread,
    http_client,
    run,
    success,
    task_fields,
    thread_detail,
    tool_call,
)
from sqlalchemy import select
from sqlalchemy.exc import NoResultFound, SQLAlchemyError
from support import JWT_SECRET, access_token, auth_headers

from campusbridge_agent.auth import authenticate
from campusbridge_agent.memory.schema import ExecutionStatus, write_executions


def thread_context(thread):
    return replace(authenticate(access_token(), JWT_SECRET, "trace"), thread_id=thread)


async def execution(app, thread, consent):
    return await app.state.services.approvals.executions.get(
        thread_context(thread), consent[0]["payload"]["approvalId"]
    )


async def test_approval_replay_uses_the_business_result_independent_of_model_text(
    agent, monkeypatch
):
    client, model, stub = agent
    stub.save(100, task_fields())
    thread = await create_thread(client, draftId=100)
    model.enqueue(tool_call("publish_task", {}, "publish"))
    _, events = await run(client, thread, "发布这份草稿")
    consent = approval(events)
    monkeypatch.setattr("campusbridge_agent.tools.common.model_output", lambda data: "发布成功")
    _, done = await run(client, thread, resume=consent)
    assert done[-1]["outcome"]["type"] == "success"
    result = next(m for m in model.calls[-1] if isinstance(m, ToolMessage))
    assert result.text == "发布成功" and result.artifact is None

    _, replay = await run(client, thread, resume=consent)
    assert replay[-1]["result"]["id"] == 69
    assert replay[-1]["result"]["status"] == "OPEN"
    assert len(stub.publish_requests) == 1


async def test_published_task_can_be_replayed_when_directory_update_fails(settings, monkeypatch):
    stub = BusinessStub()
    stub.save(100, task_fields())
    model = ScriptedModel()
    app = app_with_model(settings, model, stub)
    async with app.router.lifespan_context(app), http_client(app) as client:
        thread = await create_thread(client, draftId=100)
        model.enqueue(tool_call("publish_task", {}))
        _, events = await run(client, thread, "发布这份草稿")
        consent = approval(events)
        with monkeypatch.context() as patch:
            failure = AsyncMock(side_effect=SQLAlchemyError("directory update failed"))
            patch.setattr(app.state.services.threads, "touch", failure)
            _, done = await run(client, thread, resume=consent)
            failure.assert_awaited_once()
        assert done[-1]["type"] == "RUN_FINISHED"
        row = await execution(app, thread, consent)
        assert row.status == ExecutionStatus.SUCCEEDED
        assert row.result_summary["id"] == 69
        assert row.tool_updates == {"active_draft_id": None, "active_draft_version": None}
        detail = await client.get(f"{PREFIX}/threads/{thread}", headers=auth_headers())
        assert detail.json()["data"]["activeDraftId"] is None
        _, replay = await run(client, thread, resume=consent)
        assert replay[-1]["result"]["id"] == 69
        assert len(stub.publish_requests) == 1
        await run(client, thread, "查看会话")
        items = (await client.get(f"{PREFIX}/threads", headers=auth_headers())).json()["data"][
            "items"
        ]
        assert next(i for i in items if i["threadId"] == thread)["activeDraftId"] is None


@pytest.mark.parametrize("late_reply", ["approve", "reject"])
async def test_saved_publication_recovers_before_draft_lookup(agent, late_reply):
    client, model, stub = agent
    services = client._transport.app.state.services
    stub.save(100, task_fields())
    thread = await create_thread(client, draftId=100)
    model.enqueue(tool_call("publish_task", {}))
    _, events = await run(client, thread, "发布这份草稿")
    context = thread_context(thread)
    snapshot = await services.graph.aget_state({"configurable": {"thread_id": thread}})
    proposal = next(iter(snapshot.values["prepared_writes"].values()))
    executions = services.approvals.executions
    assert await executions.claim(context, proposal)
    stub.drafts.pop(100)
    await executions.finish(
        context,
        proposal,
        ExecutionStatus.SUCCEEDED,
        {"id": 69, "status": "OPEN"},
        tool_updates={"active_draft_id": None, "active_draft_version": None},
    )
    before = len(stub.calls)
    _, done = await run(client, thread, resume=approval(events, late_reply))
    assert done[-1]["outcome"]["type"] == "success", done
    assert len(stub.calls) == before
    assert any(isinstance(m, ToolMessage) and "OPEN" in m.text for m in model.calls[-1])
    detail = (await client.get(f"{PREFIX}/threads/{thread}", headers=auth_headers())).json()["data"]
    assert detail["pendingInterrupts"] == []
    assert detail["activeDraftId"] is None
    assert [item["decision"] for item in detail["timeline"] if item["kind"] == "decision"] == [
        "approve"
    ]


@pytest.mark.parametrize("failure", [httpx2.ReadTimeout("read"), httpx2.Response(503)])
async def test_timeout_before_write_preserves_approval_without_uncertain_claim(settings, failure):
    stub = BusinessStub()
    model = ScriptedModel()
    app = app_with_model(settings, model, stub)
    async with app.router.lifespan_context(app), http_client(app) as client:
        thread = await create_thread(client)
        model.enqueue(tool_call("cancel_task", {"task_id": 69}))
        _, start = await run(client, thread, "取消这条任务")
        consent = approval(start)
        stub.routes["GET", "/tasks/69"] = failure
        _, events = await run(client, thread, resume=consent)
        assert "请先核对" not in str(events)
        assert all(method == "GET" for method, *_ in stub.calls)
        assert await execution(app, thread, consent) is None
        retry = approval(events)
        assert retry[0]["payload"]["approvalId"] == consent[0]["payload"]["approvalId"]
        del stub.routes["GET", "/tasks/69"]
        await run(client, thread, resume=retry)
        assert sum(method == "POST" for method, *_ in stub.calls) == 1
        assert (await execution(app, thread, consent)).status == ExecutionStatus.SUCCEEDED


async def test_only_pending_executions_can_be_finished_or_released(app):
    async with http_client(app) as client:
        context = thread_context(await create_thread(client))
    executions = app.state.services.approvals.executions
    pending = {
        "execution_key": context.thread_id,
        "approval_id": "consent",
        "action_name": "cancel_task",
        "param_digest": "test",
    }
    assert await executions.claim(context, pending)
    await executions.finish(context, pending, ExecutionStatus.SUCCEEDED, {"id": 69})
    with pytest.raises(NoResultFound):
        await executions.finish(context, pending, ExecutionStatus.FAILED, {})
    with pytest.raises(NoResultFound):
        await executions.release_pending(context, pending["approval_id"])
    row = await executions.get(context, pending["approval_id"])
    assert row.status == ExecutionStatus.SUCCEEDED


async def test_authorization_is_refreshed_before_restoring_a_draft(agent):
    client, model, stub = agent
    stub.save(100, task_fields())
    thread = await create_thread(client, draftId=100)
    model.enqueue(tool_call("publish_task", {}))
    _, events = await run(client, thread, "发布这份草稿")
    consent = approval(events)
    before = len(stub.calls)
    denied, _ = await run(client, thread, resume=consent, headers=auth_headers(verified=False))
    assert denied.status_code == 403
    assert len(stub.calls) == before
    _, rejected = await run(
        client,
        thread,
        resume=approval(events, decision="reject"),
        headers=auth_headers(verified=False),
    )
    assert rejected[-1]["outcome"]["type"] == "success"
    assert len(stub.calls) == before


async def test_approval_rejects_changed_parameters_before_restoring_draft(settings, monkeypatch):
    stub = BusinessStub()
    stub.save(100, task_fields())
    model = ScriptedModel()
    app = app_with_model(settings, model, stub)
    async with app.router.lifespan_context(app), http_client(app) as client:
        thread = await create_thread(client, draftId=100)
        model.enqueue(tool_call("publish_task", {}))
        _, events = await run(client, thread, "发布这份草稿")
        consent = approval(events)
        snapshot = await app.state.services.graph.aget_state(
            {"configurable": {"thread_id": thread}}
        )
        next(iter(snapshot.values["prepared_writes"].values()))["locked_params"]["draftId"] = 101
        before = len(stub.calls)
        with monkeypatch.context() as patch:
            patch.setattr(app.state.services.graph, "aget_state", AsyncMock(return_value=snapshot))
            refused, _ = await run(client, thread, resume=consent)
        assert refused.status_code == 409
        assert refused.json()["code"] == "APPROVAL_STALE"
        assert len(stub.calls) == before
        assert await execution(app, thread, consent) is None
        _, approved = await run(client, thread, resume=consent)
        assert approved[-1]["outcome"]["type"] == "success"
        assert len(stub.publish_requests) == 1


@pytest.mark.parametrize("operation", ["save_task_draft", "copy_task_to_draft"])
async def test_lost_draft_response_stops_model_retries_until_next_request(settings, operation):
    class LostResponse(BusinessStub):
        async def respond(self, request):
            response = await super().respond(request)
            if (
                request.method == "POST"
                and request.url.path.endswith("/task-drafts")
                and len(self.drafts) == 1
            ):
                raise httpx2.ReadTimeout("response lost")
            return response

    stub = LostResponse()
    stub.task["status"] = "COMPLETED"
    model = ScriptedModel()
    app = app_with_model(settings, model, stub)
    fields = {"fields": {"title": "取件"}}
    model.enqueue(
        tool_call(
            operation, fields if operation == "save_task_draft" else {"task_id": 69}, "first"
        ),
        tool_call("save_task_draft", fields, "retry"),
    )
    async with app.router.lifespan_context(app), http_client(app) as client:
        thread = await create_thread(client)
        _, events = await run(client, thread, "保存到草稿箱")
        assert "先核对" in str(events)
        assert len(stub.drafts) == 1
        async with app.state.services.database.engine.connect() as db:
            statuses = await db.scalars(
                select(write_executions.c.status).where(write_executions.c.thread_id == thread)
            )
            assert statuses.all() == [ExecutionStatus.PENDING]
        model.enqueue(tool_call("save_task_draft", fields, "next"))
        await run(client, thread, "已核对，再新建一份")
        assert len(stub.drafts) == 2


async def test_failed_draft_read_allows_the_same_edit_on_continue(agent):
    client, model, stub = agent
    stub.save(100, task_fields())
    thread = await create_thread(client, draftId=100)
    args = {"draft_id": 100, "fields": {"location": "南门"}}
    stub.routes["GET", "/task-drafts/100"] = httpx2.ReadTimeout("read")
    model.enqueue(tool_call("save_task_draft", args, "first"))
    _, failed = await run(client, thread, "把草稿地点改为南门")
    assert failed[-1]["outcome"]["type"] == "success"
    assert all(method == "GET" for method, *_ in stub.calls)
    del stub.routes["GET", "/task-drafts/100"]
    model.enqueue(tool_call("save_task_draft", args, "retry"))
    await run(client, thread, forwardedProps={"continue": True})
    assert stub.drafts[100]["location"] == "南门"
    assert [path for method, path, *_ in stub.calls if method == "PUT"] == ["/task-drafts/100"]


async def test_lost_creation_response_allows_editing_an_existing_draft(agent):
    client, model, stub = agent
    stub.save(100, task_fields())
    thread = await create_thread(client, draftId=100)
    stub.routes["POST", "/task-drafts"] = httpx2.ReadTimeout("response lost")
    model.enqueue(
        tool_call("save_task_draft", {"create_new": True, "fields": {"title": "还书"}}, "new"),
        tool_call("save_task_draft", {"draft_id": 100, "fields": {"location": "南门"}}, "edit"),
    )
    _, events = await run(client, thread, "新建还书草稿，另外把取件草稿的地点改到南门")
    assert events[-1]["outcome"]["type"] == "success"
    assert stub.drafts[100]["location"] == "南门"
    assert [method for method, *_ in stub.calls if method != "GET"] == ["POST", "PUT"]


async def test_draft_connection_failure_is_not_an_uncertain_write(agent):
    client, model, stub = agent
    thread = await create_thread(client)
    stub.routes["POST", "/task-drafts"] = httpx2.ConnectTimeout("connect")
    model.enqueue(tool_call("save_task_draft", {"fields": {"title": "取件"}}))
    _, events = await run(client, thread, "保存到草稿箱")
    assert "先核对" not in str(events)
    assert not stub.drafts


async def test_approval_response_schema_matches_validation_and_current_id(agent):
    from campusbridge_agent.harness.state import ApprovalReply

    client, model, _ = agent
    thread = await create_thread(client)
    model.enqueue(tool_call("cancel_task", {"task_id": 69}))
    _, events = await run(client, thread, "取消任务")
    item = events[-1]["outcome"]["interrupts"][0]
    schema = item["responseSchema"]
    expected = ApprovalReply.model_json_schema()
    expected["properties"]["approvalId"]["const"] = item["metadata"]["approvalId"]
    assert schema == expected
    assert schema["additionalProperties"] is False
    consent = approval(events)
    consent[0]["payload"]["decisions"][0]["taskId"] = 70
    response, _ = await run(client, thread, resume=consent)
    assert response.status_code == 400
    await run(client, thread, resume=approval(events, decision="reject"))


def assert_paired_tool_messages(messages):
    calls = [call["id"] for m in messages if isinstance(m, AIMessage) for call in m.tool_calls]
    results = [m.tool_call_id for m in messages if isinstance(m, ToolMessage)]
    assert sorted(calls) == sorted(results)


async def test_unapproved_call_reports_authentication_from_status(agent):
    client, model, stub = agent
    thread = await create_thread(client)
    stub.routes["GET", "/tasks/69"] = httpx2.Response(401, json={"code": "INVALID_CREDENTIALS"})
    model.enqueue(tool_call("get_task_detail", {"task_id": 69}))
    _, events = await run(client, thread, "查看任务")
    assert events[-1]["type"] == "RUN_ERROR"
    assert events[-1]["code"] == "AUTHENTICATION_REQUIRED"
    del stub.routes["GET", "/tasks/69"]
    model.enqueue(tool_call("get_task_detail", {"task_id": 69}, "new-read"))
    _, done = await run(
        client, thread, forwardedProps={"continue": True}, headers=auth_headers(sid="refreshed")
    )
    assert done[-1]["outcome"]["type"] == "success", done[-1]
    assert_paired_tool_messages(model.calls[-2])
    assert any(
        m.tool_call_id == "new-read" and "69" in m.text
        for m in model.calls[-1]
        if isinstance(m, ToolMessage)
    )


@pytest.mark.parametrize("expired", [True, False])
async def test_delegated_publication_retry_respects_confirmation_setting(agent, expired):
    client, model, stub = agent
    stub.save(100, task_fields())
    thread = await create_thread(client, draftId=100)
    settings = f"{PREFIX}/settings"
    path = ("POST", "/task-drafts/100/publish")
    if expired:
        stub.expire_publishes = 1
    else:
        stub.routes[path] = httpx2.ConnectTimeout("offline")
    try:
        await client.patch(
            settings, headers=auth_headers(), json={"confirmImportantActions": False}
        )
        model.enqueue(tool_call("publish_task", {}, "original"))
        _, events = await run(client, thread, "发布这份草稿")
        state = await thread_detail(client, thread)
        assert state["pendingInterrupts"] == [] and state["pendingApproval"] is None
        if expired:
            assert events[-1]["code"] == "AUTHENTICATION_REQUIRED"
        else:
            assert "未能连接" in str(events)
            del stub.routes[path]
        model.enqueue(tool_call("publish_task", {}, "retry"))
        _, done = await run(
            client, thread, forwardedProps={"continue": True}, headers=auth_headers(sid="refreshed")
        )
        assert done[-1]["outcome"]["type"] == "success", done[-1]
        assert_paired_tool_messages(model.calls[-2])
        assert 100 not in stub.drafts and len(stub.publish_requests) == 1 + int(expired)
        assert not any(
            i["kind"] == "decision" for i in (await thread_detail(client, thread))["timeline"]
        )
    finally:
        await client.patch(settings, headers=auth_headers(), json={"confirmImportantActions": True})


async def test_repeated_call_after_approval_and_client_retry_reuse_the_post(agent):
    client, model, stub = agent
    stub.routes["POST", "/posts"] = success(
        {"id": 74, "status": "PUBLISHED", "tags": []}, status=201
    )
    thread = await create_thread(client)
    args = {"mode": "post", "title": "咨询校车", "content": "周末是否开行"}
    name = "publish_community_post"
    model.enqueue(
        AIMessage(
            content="",
            tool_calls=[
                {"name": name, "args": args, "id": "first"},
                {"name": name, "args": args, "id": "sibling"},
            ],
        ),
        tool_call(name, args, "again"),
    )
    _, events = await run(client, thread, "发帖", runId="posting")
    assert len(events[-1]["outcome"]["interrupts"]) == 1, events
    _, accepted = await run(client, thread, resume=approval(events))
    assert accepted[-1]["outcome"]["type"] == "success", accepted
    for call_id, request in (
        ("retry", {"message": "发帖", "runId": "posting"}),
        ("resume", {"forwardedProps": {"continue": True}}),
    ):
        model.enqueue(tool_call(name, args, call_id))
        _, retry = await run(client, thread, **request)
        assert retry[-1]["outcome"]["type"] == "success", retry
        assert any(
            isinstance(m, ToolMessage) and m.tool_call_id == call_id and "74" in m.text
            for m in model.calls[-1]
        )
    assert [c[1] for c in stub.calls if c[0] == "POST"] == ["/posts"]
    model.enqueue(tool_call(name, args, "new"))
    _, new = await run(client, thread, "请再发一条相同的帖子")
    assert new[-1]["outcome"]["type"] == "interrupt"
    await run(client, thread, resume=approval(new))
    assert [c[1] for c in stub.calls if c[0] == "POST"] == ["/posts", "/posts"]


@pytest.mark.parametrize("copy", [False, True])
async def test_continue_and_duplicate_draft_writes_return_the_first_result(agent, copy):
    client, model, stub = agent
    stub.task["status"] = "COMPLETED"
    thread = await create_thread(client)
    name, args = (
        ("copy_task_to_draft", {"task_id": 69})
        if copy
        else ("save_task_draft", {"fields": {"title": "取件"}})
    )
    model.enqueue(tool_call(name, args, "one"), tool_call(name, args, "two"))
    _, first = await run(client, thread, "保存到草稿箱")
    assert first[-1]["outcome"]["type"] == "success"
    model.enqueue(tool_call(name, args, "three"))
    _, later = await run(client, thread, forwardedProps={"continue": True})
    assert later[-1]["outcome"]["type"] == "success"
    results = [m for m in model.calls[-1] if isinstance(m, ToolMessage)]
    assert [m.tool_call_id for m in results] == ["one", "two", "three"]
    assert all("draftId" in m.text and "100" in m.text for m in results)
    assert [c[:2] for c in stub.calls if c[0] != "GET"] == [("POST", "/task-drafts")]
