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
    post_draft,
    run,
    task_fields,
    tool_call,
)
from support import auth_headers


@pytest.fixture
async def agent(settings):
    stub = BusinessStub()
    model = ScriptedModel()
    app = app_with_model(settings, model, stub)
    async with app.router.lifespan_context(app), http_client(app) as client:
        yield client, model, stub


async def fill_draft(client, model, thread_id):
    model.enqueue(
        tool_call("sync_task_draft", {"fields": task_fields()}), AIMessage(content="草稿已保存")
    )
    response, events = await run(client, thread_id, "帮我起草一份取快递任务")
    assert response.status_code == 200
    assert response.headers["content-type"].startswith("text/event-stream")
    assert response.headers["X-Accel-Buffering"] == "no"
    assert events[-1]["type"] == "RUN_FINISHED", events
    assert any(event["type"] == "TOOL_CALL_RESULT" for event in events), events
    chunks = [item["delta"] for item in events if item["type"] == "TEXT_MESSAGE_CONTENT"]
    assert len(chunks) > 1 and "".join(chunks) == "草稿已保存"
    assert any(event["type"] == "ACTIVITY_SNAPSHOT" for event in events)


async def test_conversation_and_form_share_draft_without_llm_on_form(agent):
    client, model, stub = agent
    thread = await create_thread(client)
    await fill_draft(client, model, thread)
    count = len(model.calls)
    form = await post_draft(client, thread, 1, {"rewardAmount": 18})
    assert form.status_code == 200, form.text
    assert form.json()["data"]["draft"]["stateVersion"] == 2
    assert (
        form.json()["data"]["a2uiOperations"][0]["updateDataModel"]["value"]["fields"][
            "rewardAmount"
        ]
        == 18
    )
    assert len(model.calls) == count
    _, events = await run(client, thread, "刚才填的报酬是多少")
    assert events[-1]["outcome"]["type"] == "success", events
    assert any('"rewardAmount": 18' in str(message.content) for message in model.calls[-1])
    assert stub.drafts[100]["rewardAmount"] == 18


async def test_external_edit_merges_unrelated_fields_and_reports_same_field_conflict(agent):
    client, model, stub = agent
    thread = await create_thread(client)
    await fill_draft(client, model, thread)
    stub.save(100, {**stub.drafts[100], "location": "图书馆东门"})
    merged = await post_draft(client, thread, 1, {"rewardAmount": 12})
    assert merged.status_code == 200, merged.text
    assert stub.drafts[100]["location"] == "图书馆东门"
    assert stub.drafts[100]["rewardAmount"] == 12
    stub.save(100, {**stub.drafts[100], "rewardAmount": 19})
    count = len([call for call in stub.calls if call[0] == "PUT"])
    conflict = await post_draft(client, thread, 2, {"rewardAmount": 16})
    assert conflict.status_code == 409, conflict.text
    assert conflict.json()["errors"] == [
        {"field": "rewardAmount", "previous": 12, "remote": 19, "proposed": 16},
    ]
    assert len([call for call in stub.calls if call[0] == "PUT"]) == count


async def test_unverified_user_has_local_preview_and_no_business_draft_call(agent):
    client, model, stub = agent
    headers = auth_headers(verified=False)
    thread = await create_thread(client, headers)
    model.enqueue(tool_call("sync_task_draft", {"fields": {"title": "先整理需求"}}))
    _, events = await run(client, thread, "我还没有实名，先帮我起草", headers=headers)
    assert events[-1]["outcome"]["type"] == "success", events
    state = (await client.get(f"{PREFIX}/threads/{thread}", headers=headers)).json()["data"]
    assert state["activeDraft"]["persisted"] is False
    assert state["activeDraft"]["draftId"] is None
    assert not [call for call in stub.calls if call[1].startswith("/task-drafts")]


async def test_form_edit_invalidates_previous_approval_without_business_write(agent):
    client, model, stub = agent
    thread = await create_thread(client, taskId=69)
    await fill_draft(client, model, thread)
    model.enqueue(tool_call("publish_task", {}, "publish"))
    _, events = await run(client, thread, "发布草稿")
    snapshot = next(event["snapshot"] for event in events if event["type"] == "STATE_SNAPSHOT")
    assert set(snapshot) == {
        "activeDraft",
        "activeTaskContext",
        "stateVersion",
        "pendingApproval",
        "briefingDone",
    }
    assert snapshot["activeTaskContext"] == {"taskId": 69}
    pending = next(
        patch["value"]
        for event in events
        if event["type"] == "STATE_DELTA"
        for patch in event["delta"]
        if patch["path"] == "/pendingApproval" and patch["value"]
    )
    assert set(pending) == {"approvalId", "actionName", "stateVersion", "riskSummary"}
    assert pending["actionName"] == "publish_task"
    response = await client.get(f"{PREFIX}/threads/{thread}", headers=auth_headers())
    assert response.json()["data"]["activeTaskContext"] == {"taskId": 69}
    assert {
        key: value
        for key, value in response.json()["data"]["pendingApproval"].items()
        if key != "summary"
    } == pending
    resume = approval(events)
    assert any(
        "ApprovalConfirmPanel" in str(event)
        for event in events
        if event["type"] == "ACTIVITY_SNAPSHOT"
    )
    assert not stub.publish_requests
    form = await post_draft(client, thread, 1, {"rewardAmount": 17})
    assert form.status_code == 200, form.text
    count = len(stub.calls)
    response, _ = await run(client, thread, resume=resume)
    assert response.status_code == 409, response.text
    assert response.json()["code"] == "APPROVAL_STALE"
    assert len(stub.calls) == count
    model.enqueue(tool_call("publish_task", {}, "re-publish"))
    _, events = await run(client, thread, "请用最新草稿发布")
    assert approval(events)[0]["payload"]["stateVersion"] == 2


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
    assert data["activeDraft"]["draftId"] == 100
    assert data["activeDraftId"] == 100
    assert data["activeDraft"]["fields"]["title"] == stub.task["title"]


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
