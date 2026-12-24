from dataclasses import replace
from unittest.mock import AsyncMock

import httpx2
import pytest
from scripted import (
    PREFIX,
    BusinessStub,
    ScriptedModel,
    app_with_model,
    approval,
    create_thread,
    http_client,
    run,
    task_fields,
    tool_call,
)
from sqlalchemy.exc import NoResultFound, SQLAlchemyError
from support import JWT_SECRET, access_token, auth_headers

from campusbridge_agent.auth import authenticate
from campusbridge_agent.memory.schema import ExecutionStatus


def thread_context(thread=None):
    return replace(authenticate(access_token(), JWT_SECRET, "trace"), thread_id=thread)


async def execution(app, thread, consent):
    return await app.state.services.approvals.executions.get(
        thread_context(thread), consent[0]["payload"]["approvalId"]
    )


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
    thread = await app.state.services.threads.create(thread_context(), None)
    context = thread_context(thread.thread_id)
    executions = app.state.services.approvals.executions
    pending = {"approval_id": "consent", "action_name": "cancel_task", "param_digest": "test"}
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
        snapshot.values["pending_approval"]["locked_params"]["draftId"] = 101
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
        model.enqueue(tool_call("save_task_draft", fields, "next"))
        await run(client, thread, "已核对，再新建一份")
        assert len(stub.drafts) == 2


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


async def test_unapproved_call_reports_authentication_from_status(agent):
    client, model, stub = agent
    thread = await create_thread(client)
    stub.routes["GET", "/tasks/69"] = httpx2.Response(401, json={"code": "INVALID_CREDENTIALS"})
    model.enqueue(tool_call("get_task_detail", {"task_id": 69}))
    _, events = await run(client, thread, "查看任务")
    assert events[-1]["type"] == "RUN_ERROR"
    assert events[-1]["code"] == "AUTHENTICATION_REQUIRED"
