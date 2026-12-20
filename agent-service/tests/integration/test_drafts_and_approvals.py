import httpx2
import pytest
from langchain_core.messages import AIMessage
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
from sqlalchemy import select
from support import auth_headers

from campusbridge_agent.memory.schema import write_executions


@pytest.fixture
async def agent(settings):
    stub = BusinessStub()
    model = ScriptedModel()
    app = app_with_model(settings, model, stub)
    async with app.router.lifespan_context(app), http_client(app) as client:
        yield client, model, stub


async def fill_draft(client, model, thread_id):
    model.enqueue(
        tool_call("save_task_draft", {"fields": task_fields()}), AIMessage(content="草稿已保存")
    )
    response, events = await run(client, thread_id, "帮我起草一份取快递任务")
    assert response.status_code == 200
    assert response.headers["content-type"].startswith("text/event-stream")
    assert response.headers["X-Accel-Buffering"] == "no"
    assert events[-1]["type"] == "RUN_FINISHED", events
    assert any(event["type"] == "TOOL_CALL_RESULT" for event in events), events
    chunks = [item["delta"] for item in events if item["type"] == "TEXT_MESSAGE_CONTENT"]
    assert len(chunks) > 1 and "".join(chunks) == "草稿已保存"
    assert any("/activeDraftId" in str(event) for event in events)


async def test_draft_tools_read_latest_and_update_only_selected_fields(agent):
    client, model, stub = agent
    thread = await create_thread(client)
    await fill_draft(client, model, thread)
    stub.save(100, {**stub.drafts[100], "location": "图书馆东门"})
    model.enqueue(
        tool_call("get_task_draft", {"draft_id": 100}, "read"),
        tool_call("save_task_draft", {"fields": {"rewardAmount": 12}}, "edit"),
    )
    _, events = await run(client, thread, "把报酬改为 12")
    assert events[-1]["outcome"]["type"] == "success"
    assert "图书馆东门" in str(model.calls[-1])
    assert stub.drafts[100]["rewardAmount"] == 12
    assert stub.drafts[100]["location"] == "图书馆东门"


@pytest.mark.parametrize("action", ["publish_task", "delete_task_draft"])
async def test_native_edit_invalidates_approval_and_retires_panel(agent, action):
    client, model, stub = agent
    stub.save(100, task_fields())
    thread = await create_thread(client, draftId=100, taskId=69)
    path = f"{PREFIX}/threads/{thread}"
    model.enqueue(tool_call(action, {"draft_id": 100}))
    _, events = await run(client, thread, "处理此草稿")
    consent = approval(events)
    before = (await client.get(path, headers=auth_headers())).json()["data"]
    assert before["activeTaskContext"] == {"taskId": 69}
    assert before["pendingApproval"]["summary"] == {
        "draftId": 100,
        "draftVersion": 1,
        "draftUpdatedAt": stub.drafts[100]["updatedAt"],
    }
    assert before["pendingInterrupt"] == {
        "interruptId": consent[0]["interruptId"],
        "reason": "tool_approval",
        "message": "发布任务" if action == "publish_task" else "删除草稿",
        "surfaceId": f"panel_{consent[0]['payload']['approvalId']}",
        "approvalId": consent[0]["payload"]["approvalId"],
    }
    assert "ApprovalConfirmPanel" in str(before["timeline"])
    stub.save(100, {**stub.drafts[100], "rewardAmount": 17})
    response, _ = await run(client, thread, resume=consent)
    assert response.status_code == 409, response.text
    assert response.json()["code"] == "APPROVAL_STALE"
    assert not [c for c in stub.calls if c[0] != "GET"]
    after = (await client.get(path, headers=auth_headers())).json()["data"]
    assert after["pendingApproval"] is None
    assert after["pendingInterrupt"] is None
    assert "ApprovalConfirmPanel" not in str(after["timeline"])
    model.enqueue(tool_call(action, {"draft_id": 100}, "new-approval"))
    _, again = await run(client, thread, "按新内容处理")
    _, done = await run(client, thread, resume=approval(again))
    assert done[-1]["outcome"]["type"] == "success"
    assert 100 not in stub.drafts


async def test_approval_locks_parameters_retries_401_with_new_bearer_and_replays(agent):
    client, model, stub = agent
    thread = await create_thread(client)
    await fill_draft(client, model, thread)
    model.enqueue(tool_call("publish_task", {}, "publish"))
    _, events = await run(client, thread, "发布任务")
    consent = approval(events)
    edit = approval(events, decision="edit")
    response, _ = await run(client, thread, resume=edit)
    assert response.status_code == 400, response.text
    stub.expire_publishes = 1
    _, events = await run(client, thread, resume=consent)
    assert events[-1]["outcome"]["interrupts"][0]["reason"] == "AUTHENTICATION_REQUIRED", events
    approved = approval(events)
    assert approved[0]["payload"]["approvalId"] == consent[0]["payload"]["approvalId"]
    retry_detail = (await client.get(f"{PREFIX}/threads/{thread}", headers=auth_headers())).json()[
        "data"
    ]
    assert retry_detail["pendingInterrupt"] == {
        "interruptId": approved[0]["interruptId"],
        "reason": "AUTHENTICATION_REQUIRED",
        "message": "请刷新访问令牌后继续审批操作",
        "surfaceId": f"panel_{approved[0]['payload']['approvalId']}",
        "approvalId": approved[0]["payload"]["approvalId"],
    }
    refreshed = auth_headers(sid="new-test-session")
    _, events = await run(client, thread, resume=approved, headers=refreshed)
    assert events[-1]["outcome"]["type"] == "success", events
    assert len(stub.publish_requests) == 2
    assert stub.publish_requests[0] == stub.publish_requests[1]
    assert stub.publish_requests[0]["rewardAmount"] == 10
    assert [call[3] for call in stub.calls if call[1].endswith("/publish")][-1] == refreshed[
        "Authorization"
    ]
    _, duplicate = await run(client, thread, resume=approved, headers=refreshed)
    assert duplicate[-1]["result"]["status"] == "OPEN", duplicate
    assert len(stub.publish_requests) == 2


async def test_cancel_and_prefill_creates_new_draft_only_after_approval(agent):
    client, model, stub = agent
    thread = await create_thread(client)
    model.enqueue(tool_call("cancel_task", {"task_id": 69, "prefill_new_draft": True}))
    _, events = await run(client, thread, "取消旧任务并预填新草稿")
    resume = approval(events)
    assert stub.task["status"] == "OPEN"
    _, completed = await run(client, thread, resume=resume)
    assert completed[-1]["outcome"]["type"] == "success", completed
    assert stub.task["status"] == "CANCELLED"
    data = (await client.get(f"{PREFIX}/threads/{thread}", headers=auth_headers())).json()["data"]
    assert "activeDraft" not in data
    assert data["activeDraftId"] == 100
    assert stub.drafts[100]["title"] == stub.task["title"]


async def test_reject_approval_produces_no_write(agent):
    client, model, stub = agent
    thread = await create_thread(client)
    model.enqueue(tool_call("cancel_task", {"task_id": 69}))
    _, events = await run(client, thread, "取消任务")
    _, completed = await run(client, thread, resume=approval(events, decision="reject"))
    assert completed[-1]["outcome"]["type"] == "success", completed
    assert stub.task["status"] == "OPEN"
    state = (await client.get(f"{PREFIX}/threads/{thread}", headers=auth_headers())).json()["data"]
    assert state["pendingApproval"] is None


@pytest.mark.parametrize(
    ("failure", "status", "notice"),
    [
        (httpx2.ConnectError("connect"), None, "未能连接"),
        (httpx2.ConnectTimeout("connect"), None, "未能连接"),
        (httpx2.ReadTimeout("timeout"), "PENDING", "请先核对"),
        (httpx2.Response(503), "PENDING", "请先核对"),
        (
            httpx2.Response(422, json={"code": "TASK_REFUSED", "message": "任务已被受理"}),
            "FAILED",
            "任务已被受理",
        ),
    ],
)
async def test_write_failures_preserve_only_necessary_execution_claims(
    settings, failure, status, notice
):
    stub = BusinessStub()
    stub.routes[("POST", "/tasks/69/cancel")] = failure
    model = ScriptedModel()
    app = app_with_model(settings, model, stub)
    async with app.router.lifespan_context(app), http_client(app) as client:
        thread = await create_thread(client)
        model.enqueue(tool_call("cancel_task", {"task_id": 69}))
        _, start = await run(client, thread, "取消任务")
        consent = approval(start)
        _, final = await run(client, thread, resume=consent)
        assert notice in str(final)
        async with app.state.database.engine.connect() as connection:
            actual = await connection.scalar(
                select(write_executions.c.status).where(
                    write_executions.c.thread_id == thread,
                    write_executions.c.approval_id == consent[0]["payload"]["approvalId"],
                )
            )
        assert actual == status
        if status is None:
            assert final[-1]["outcome"]["interrupts"][0]["reason"] == "CONNECTION_RETRY"
            del stub.routes[("POST", "/tasks/69/cancel")]
            _, retried = await run(client, thread, resume=approval(final))
            assert retried[-1]["outcome"]["type"] == "success"
            assert stub.task["status"] == "CANCELLED"
        else:
            response, _ = await run(client, thread, resume=consent)
            assert response.status_code == 409
            if status == "PENDING":
                assert (
                    response.json()["code"] == "WRITE_ALREADY_ATTEMPTED"
                    and "请先核对" in response.text
                )
            assert sum(c[0] == "POST" for c in stub.calls) == 1
