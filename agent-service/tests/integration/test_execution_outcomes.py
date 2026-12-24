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
from support import JWT_SECRET, auth_headers

from campusbridge_agent.auth import authenticate
from campusbridge_agent.memory.schema import ExecutionStatus


def thread_context(thread=None):
    return authenticate(auth_headers()["Authorization"], JWT_SECRET, "trace", thread)


async def execution(app, thread, consent):
    return await app.state.executions.get(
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
            patch.setattr(app.state.threads, "touch", failure)
            _, done = await run(client, thread, resume=consent)
            failure.assert_awaited_once()
        assert done[-1]["type"] == "RUN_FINISHED"
        row = await execution(app, thread, consent)
        assert row["status"] == ExecutionStatus.SUCCEEDED
        assert row["result_summary"]["result"]["id"] == 69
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
        assert (await execution(app, thread, consent))["status"] == ExecutionStatus.SUCCEEDED


async def test_only_pending_executions_can_be_finished_or_released(app):
    thread = await app.state.threads.create(thread_context(), None)
    context = thread_context(thread.thread_id)
    executions = app.state.executions
    pending = {"approval_id": "consent", "action_name": "cancel_task", "param_digest": "test"}
    assert await executions.claim(context, pending)
    await executions.finish(context, pending, ExecutionStatus.SUCCEEDED, {"id": 69})
    with pytest.raises(NoResultFound):
        await executions.finish(context, pending, ExecutionStatus.FAILED, {})
    with pytest.raises(NoResultFound):
        await executions.release_pending(context, pending["approval_id"])
    row = await executions.get(context, pending["approval_id"])
    assert row["status"] == ExecutionStatus.SUCCEEDED
