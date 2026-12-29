import json

import httpx2
import pytest
from langchain_core.messages import AIMessage, ToolMessage
from scripted import (
    PREFIX,
    BusinessStub,
    ScriptedModel,
    app_with_model,
    approval,
    clarify,
    create_thread,
    http_client,
    run,
    task_fields,
    thread_detail,
    tool_call,
)
from sqlalchemy import select
from support import auth_headers

from campusbridge_agent.memory.schema import write_executions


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
    assert "RESOURCE_CONFLICT" in str(events)
    assert stub.drafts[100]["rewardAmount"] == 10
    model.enqueue(tool_call("save_task_draft", {"fields": {"rewardAmount": 12}}, "confirmed"))
    await run(client, thread, "已核对，继续改成 12")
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
        **{key: stub.drafts[100][key] for key in task_fields()},
        "routeHintAvailable": False,
        "draftId": 100,
        "draftVersion": 1,
        "draftUpdatedAt": stub.drafts[100]["updatedAt"],
    }
    assert before["pendingInterrupt"] == {
        "interruptId": consent[0]["interruptId"],
        "reason": "tool_approval",
        "message": "发布任务" if action == "publish_task" else "删除草稿",
        "approval": before["pendingApproval"],
        "approvalId": consent[0]["payload"]["approvalId"],
    }
    assert "ApprovalConfirmPanel" not in str(before["timeline"])
    assert (
        events[-1]["outcome"]["interrupts"][0]["metadata"]["summary"]
        == before["pendingApproval"]["summary"]
    )
    stub.save(100, {**stub.drafts[100], "rewardAmount": 17})
    response, _ = await run(client, thread, resume=consent)
    assert response.status_code == 409, response.text
    assert response.json()["code"] == "APPROVAL_STALE"
    assert not [c for c in stub.calls if c[0] != "GET"]
    after = (await client.get(path, headers=auth_headers())).json()["data"]
    assert after["pendingApproval"] is None
    assert after["pendingInterrupt"] is None
    assert [item["decision"] for item in after["timeline"] if item["kind"] == "decision"] == [
        "approve"
    ]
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
        "approval": retry_detail["pendingApproval"],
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
    model.enqueue(clarify())
    await run(client, thread, "再帮我写个任务", headers=refreshed)
    pending = (await thread_detail(client, thread))["pendingInterrupt"]
    assert pending["reason"] == "ask_user"
    _, duplicate = await run(client, thread, resume=approved, headers=refreshed)
    assert duplicate[-1]["result"]["status"] == "OPEN"
    assert (await thread_detail(client, thread))["pendingInterrupt"] == pending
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
    assert sum(call[:2] == ("GET", "/tasks/69") for call in stub.calls) == 2
    data = (await client.get(f"{PREFIX}/threads/{thread}", headers=auth_headers())).json()["data"]
    assert "activeDraft" not in data
    assert data["activeDraftId"] == 100
    assert stub.drafts[100]["title"] == stub.task["title"]
    assert not {"deadline", "deliveryDeadline", "routeHint"} & stub.drafts[100].keys()


async def test_reject_approval_produces_no_write(agent, caplog):
    client, model, stub = agent
    thread = await create_thread(client)
    model.enqueue(tool_call("cancel_task", {"task_id": 69}))
    _, events = await run(client, thread, "取消任务")
    blocked, _ = await run(client, thread, resume=approval(events) * 2)
    assert blocked.status_code == 400
    _, completed = await run(client, thread, resume=approval(events, decision="reject"))
    assert "Blocked deserialization" not in caplog.text
    assert completed[-1]["outcome"]["type"] == "success", completed
    assert stub.task["status"] == "OPEN"
    state = (await client.get(f"{PREFIX}/threads/{thread}", headers=auth_headers())).json()["data"]
    assert state["pendingApproval"] is None
    assert [item["decision"] for item in state["timeline"] if item["kind"] == "decision"] == [
        "reject"
    ]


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
        async with app.state.services.database.engine.connect() as connection:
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


async def test_changed_terms_are_displayed_before_acceptance(agent):
    client, model, stub = agent
    stub.task.update(requesterId=202, location="新地点", rewardType="FREE")
    stub.task.pop("rewardAmount")
    thread = await create_thread(client, taskId=69, termsVersion=2)
    model.enqueue(tool_call("accept_task_directly", {"task_id": 69}))
    _, events = await run(client, thread, "接单")
    assert "任务约定已更新" in str(events)
    assert "新地点" in str(events) and "送到后发消息" in str(events)
    assert not [call for call in stub.calls if call[0] != "GET"]
    stub.routes[("POST", "/tasks/69/accept")] = httpx2.Response(
        409, json={"code": "TASK_STATE_CONFLICT"}
    )
    _, done = await run(client, thread, resume=approval(events))
    assert stub.calls[-1][2] == {"termsVersion": 3}
    assert "TASK_STATE_CONFLICT" in str(done)


async def test_replacement_proof_requires_another_review(agent):
    client, model, stub = agent
    stub.task.update(
        status="PENDING_CONFIRMATION",
        submissions=[{"proof": {"taskId": 69, "id": 4, "description": "旧说明"}}],
    )
    thread = await create_thread(client)
    model.enqueue(tool_call("get_fulfillment_detail", {"task_id": 69}, "read"))
    await run(client, thread, "查看交付")
    stub.task.update(submissions=[{"proof": {"taskId": 69, "id": 5, "description": "新说明"}}])
    model.enqueue(tool_call("handle_completion_proof", {"task_id": 69, "action": "confirm"}))
    _, events = await run(client, thread, "验收")
    assert "凭证已更换" in str(events)
    assert events[-1]["outcome"]["type"] == "success"
    assert all(call[0] == "GET" for call in stub.calls)


async def test_publisher_can_delegate_review_of_proof_with_attachments(agent):
    client, model, stub = agent
    stub.task.update(
        status="PENDING_CONFIRMATION",
        rewardType="FREE",
        submissions=[
            {
                "proof": {"taskId": 69, "id": 5, "description": "附图说明"},
                "attachments": [{"id": 8}],
            }
        ],
    )
    stub.task.pop("rewardAmount")
    stub.routes["POST", "/tasks/69/completion/confirm"] = httpx2.Response(204)
    thread = await create_thread(client)
    args = {"task_id": 69, "action": "confirm"}
    model.enqueue(tool_call("handle_completion_proof", args, "first"))
    _, events = await run(client, thread, "按交付说明验收")
    approval(events)
    summary = events[-1]["outcome"]["interrupts"][0]["metadata"]["summary"]
    assert summary["attachmentCount"] == 1
    assert summary["proofId"] == 5
    assert "附图说明" in str(events) and "结算" not in str(events)
    assert all(method == "GET" for method, *_ in stub.calls)
    _, done = await run(client, thread, resume=approval(events))
    assert done[-1]["outcome"]["type"] == "success"
    assert stub.calls[-1][:3] == ("POST", "/tasks/69/completion/confirm", {"proofId": 5})


async def test_edit_uses_locked_terms_and_keeps_private_hint_out_of_panel(agent):
    client, model, stub = agent
    stub.task["routeHint"] = "仅原生页面可见"
    stub.routes[("PUT", "/tasks/69")] = {**stub.task, "termsVersion": 4, "location": "西门"}
    thread = await create_thread(client)
    model.enqueue(tool_call("edit_task", {"task_id": 69, "fields": {"location": "西门"}}))
    _, events = await run(client, thread, "修改取件地点")
    assert "西门" in str(events) and stub.task["routeHint"] not in str(events)
    await run(client, thread, resume=approval(events))
    method, path, body, _ = stub.calls[-1]
    assert (method, path) == ("PUT", "/tasks/69")
    assert body["termsVersion"] == 3 and body["routeHint"] == stub.task["routeHint"]
    assert body["location"] == "西门" and body["rewardAmount"] == 10
    assert "routeHintAvailable" not in body


async def test_edit_uses_the_same_normalized_fields_for_approval_and_submission(agent):
    client, model, stub = agent
    thread = await create_thread(client)
    stub.routes["PUT", "/tasks/69"] = {**stub.task, "termsVersion": 4}
    patch = {"requiresProof": True, "deliveryDeadline": "2030-04-13T08:00:00Z"}
    model.enqueue(tool_call("edit_task", {"task_id": 69, "fields": patch}))
    _, events = await run(client, thread, "调整交付要求")
    detail = (await client.get(f"{PREFIX}/threads/{thread}", headers=auth_headers())).json()["data"]
    locked = detail["pendingApproval"]["summary"]
    assert locked["requiresProof"] is True
    assert locked["deliveryDeadline"] == "2030-04-13T16:00:00"
    await run(client, thread, resume=approval(events))
    submitted = stub.calls[-1][2]
    assert {key: submitted[key] for key in patch} == {key: locked[key] for key in patch}


async def test_edit_without_private_hint_submits_approved_version_directly(agent):
    client, model, stub = agent
    stub.routes["PUT", "/tasks/69"] = httpx2.Response(
        409, json={"code": "TASK_STATE_CONFLICT", "message": "任务状态已变化"}
    )
    thread = await create_thread(client)
    model.enqueue(tool_call("edit_task", {"task_id": 69, "fields": {"location": "西门"}}))
    _, events = await run(client, thread, "修改取件地点")
    _, done = await run(client, thread, resume=approval(events))
    assert [method for method, *_ in stub.calls] == ["GET", "PUT"]
    body = stub.calls[-1][2]
    assert body["termsVersion"] == 3
    assert not {"taskId", "routeHintAvailable", "routeHint"} & body.keys()
    assert "TASK_STATE_CONFLICT" in str(done)


async def test_edit_rejects_a_newer_private_hint_without_sending_it_to_the_model(agent):
    client, model, stub = agent
    stub.task["routeHint"] = "原提示"
    thread = await create_thread(client)
    model.enqueue(tool_call("edit_task", {"task_id": 69, "fields": {"location": "西门"}}))
    _, events = await run(client, thread, "修改取件地点")
    stub.task.update(routeHint="新提示", termsVersion=4)
    _, done = await run(client, thread, resume=approval(events))
    assert "APPROVAL_STALE" in str(done)
    assert [method for method, *_ in stub.calls] == ["GET", "GET"]
    for private in ("原提示", "新提示"):
        assert private not in str((events, done, model.calls))


@pytest.mark.parametrize("changed", [False, True])
async def test_extension_checks_the_approved_deadline(agent, changed):
    client, model, stub = agent
    stub.task.update(status="IN_PROGRESS", deliveryDeadline="2030-04-12T13:00:00")
    path = "/tasks/69/extend"
    stub.routes["POST", path] = {**stub.task, "deliveryDeadline": "2030-04-13T16:00:00"}
    thread = await create_thread(client)
    model.enqueue(
        tool_call(
            "extend_task_deadline", {"task_id": 69, "delivery_deadline": "2030-04-13T08:00:00Z"}
        )
    )
    _, events = await run(client, thread, "延到明天下午四点")
    assert "2030-04-12T13:00:00" in str(events) and "2030-04-13T16:00:00" in str(events)
    if changed:
        stub.task["deliveryDeadline"] = "2030-04-12T15:00:00"
    _, done = await run(client, thread, resume=approval(events))
    writes = [body for method, url, body, _ in stub.calls if url == path]
    if changed:
        assert not writes and "交付期限已变化" in str(done)
    else:
        assert writes == [{"deliveryDeadline": "2030-04-13T16:00:00"}]


@pytest.mark.parametrize(
    "action, initiator, status",
    [("ACCEPT", 202, "ACCEPTED"), ("REJECT", 202, "REJECTED"), ("WITHDRAW", 101, "WITHDRAWN")],
)
async def test_each_release_decision_requires_approval(agent, action, initiator, status):
    client, model, stub = agent
    stub.task.update(
        status="IN_PROGRESS",
        providerId=202,
        negotiations=[
            {"id": 7, "initiatorId": initiator, "status": "PENDING", "reason": "时间冲突"}
        ],
    )
    path = "/tasks/69/negotiations/7/decision"
    stub.routes["POST", path] = {"id": 7, "status": status}
    thread = await create_thread(client)
    args = {"task_id": 69, "negotiation_id": 7, "action": action}
    body = {"action": action}
    if action == "REJECT":
        body["rejectionReason"] = args["rejection_reason"] = "仍需交付"
    model.enqueue(tool_call("handle_task_release", args))
    _, events = await run(client, thread, "处理解除申请")
    assert "时间冲突" in str(events)
    assert ("10 元报酬将退回" in str(events)) == (action == "ACCEPT")
    assert not any(url == path for _, url, *_ in stub.calls)
    _, done = await run(client, thread, resume=approval(events))
    assert [sent for _, url, sent, _ in stub.calls if url == path] == [body]
    result = next(json.loads(e["content"]) for e in done if e["type"] == "TOOL_CALL_RESULT")
    assert result == {"id": 7, "taskId": 69, "status": status}


@pytest.mark.parametrize("initiator, status", [(101, "PENDING"), (202, "EXPIRED")])
async def test_release_cannot_accept_own_or_expired_request(agent, initiator, status):
    client, model, stub = agent
    stub.task.update(
        status="IN_PROGRESS",
        providerId=202,
        negotiations=[{"id": 7, "initiatorId": initiator, "status": status}],
    )
    thread = await create_thread(client)
    model.enqueue(
        tool_call("handle_task_release", {"task_id": 69, "negotiation_id": 7, "action": "ACCEPT"})
    )
    _, events = await run(client, thread, "同意解除")
    assert "VALIDATION_FAILED" in str(events)
    assert all(method != "POST" for method, *_ in stub.calls)


async def test_empty_reviews_return_a_structured_result(agent):
    client, model, stub = agent
    stub.routes["GET", "/tasks/69/reviews"] = []
    thread = await create_thread(client)
    model.enqueue(tool_call("get_task_reviews", {"task_id": 69}))
    await run(client, thread, "查看评价")
    result = next(m for m in model.calls[-1] if isinstance(m, ToolMessage))
    assert json.loads(result.content) == {"taskId": 69, "items": []}


@pytest.mark.parametrize("update", [{"termsVersion": 4}, {"candidateCount": 1}])
async def test_cancel_requires_new_confirmation_after_change(agent, update):
    client, model, stub = agent
    thread = await create_thread(client)
    model.enqueue(tool_call("cancel_task", {"task_id": 69}))
    _, events = await run(client, thread, "取消这条任务")
    stub.task.update(update)
    _, done = await run(client, thread, resume=approval(events))
    assert "APPROVAL_STALE" in str(done)
    assert all(call[0] == "GET" for call in stub.calls)


async def test_old_application_card_cannot_select_or_withdraw_another_application(agent):
    client, model, stub = agent
    stub.task["matchingMode"] = "APPLICATION"
    thread = await create_thread(client)
    for name, args in [
        ("withdraw_task_application", {}),
        ("select_task_applicant", {"task_id": 69}),
    ]:
        model.enqueue(tool_call(name, {**args, "application_id": 9}, name))
        _, events = await run(
            client,
            thread,
            forwardedProps={
                "userAction": {
                    "name": name,
                    "surfaceId": "applicants",
                    "sourceComponentId": "root",
                    "context": {"applicationId": 8},
                }
            },
        )
        assert "所选申请已变化" in str(events)
    assert all(call[0] == "GET" for call in stub.calls)


@pytest.mark.parametrize("task_id", [68, 69])
@pytest.mark.parametrize("action", ["select_task_applicant", "handle_task_release"])
async def test_explicit_task_limits_the_scope_of_card_references(agent, action, task_id):
    client, model, stub = agent
    thread = await create_thread(client)
    if action == "select_task_applicant":
        stub.task["matchingMode"] = "APPLICATION"
        stub.routes["GET", "/tasks/69/applications"] = [
            {"applicationId": 9, "applicantId": 202, "status": "PENDING", "nickname": "测试同学"}
        ]
        args = {"task_id": 69, "application_id": 9}
        refs = {"taskId": task_id, "applicationId": 8}
    else:
        stub.task.update(
            status="IN_PROGRESS",
            providerId=202,
            negotiations=[{"id": 9, "initiatorId": 202, "status": "PENDING", "reason": "无法交付"}],
        )
        args = {"task_id": 69, "negotiation_id": 9, "action": "ACCEPT"}
        refs = {"taskId": task_id, "negotiationId": 8}
    model.enqueue(tool_call(action, args))
    _, events = await run(
        client, thread, "处理任务 69 的申请 9", forwardedProps={"references": refs}
    )
    if task_id == 69:
        assert "申请已变化" in str(events)
        assert (await thread_detail(client, thread))["pendingApproval"] is None
    else:
        assert events[-1]["outcome"]["interrupts"][0]["metadata"]["summary"]["taskId"] == 69
        await run(client, thread, resume=approval(events, "reject"))
    assert all(call[0] == "GET" for call in stub.calls)


async def test_parallel_fulfillment_reads_keep_each_result(agent):
    client, model, stub = agent
    stub.routes["GET", "/tasks/70"] = {**stub.task, "id": 70}
    thread = await create_thread(client, taskId=68, termsVersion=1)
    model.enqueue(
        AIMessage(
            content="",
            tool_calls=[
                {"name": "get_fulfillment_detail", "args": {"task_id": tid}, "id": str(tid)}
                for tid in (69, 70)
            ],
        )
    )
    _, events = await run(client, thread, "查看两件任务进度")
    assert events[-1]["type"] == "RUN_FINISHED"
    assert {json.loads(e["content"])["id"] for e in events if e["type"] == "TOOL_CALL_RESULT"} == {
        69,
        70,
    }
    response = await client.get(f"{PREFIX}/threads/{thread}", headers=auth_headers())
    assert response.json()["data"]["activeTaskContext"] == {"taskId": 68, "termsVersion": 1}


async def test_invalid_write_fields_do_not_open_an_approval(agent):
    client, model, stub = agent
    thread = await create_thread(client)
    for name, args in [
        ("submit_task_application", {"message": "   "}),
        ("submit_completion_proof", {"description": "甲" * 1001}),
        ("manage_task_dispute", {"mode": "open", "text": "  "}),
        ("submit_fulfillment_review", {"rating": 6}),
        ("extend_task_deadline", {"delivery_deadline": 1780000000}),
        ("cancel_task", {"prefill_new_draft": "false"}),
    ]:
        model.enqueue(tool_call(name, {"task_id": 69, **args}, name))
        _, events = await run(client, thread, "提交")
        assert "VALIDATION_FAILED" in str(events)
    assert not stub.calls


@pytest.mark.parametrize("mode", ["open", "add_evidence"])
async def test_dispute_approval_requires_one_matching_target(agent, mode):
    client, model, stub = agent
    thread = await create_thread(client)
    model.enqueue(
        tool_call(
            "manage_task_dispute",
            {"mode": mode, "task_id": 69, "dispute_id": 71, "text": "约定的内容没有交付"},
        )
    )
    _, events = await run(client, thread, "提交争议说明")
    assert events[-1]["outcome"]["type"] == "success"
    assert "VALIDATION_FAILED" in str(events)
    assert not stub.calls


@pytest.mark.parametrize("reason,expected", [("  仍需按时交付  ", "仍需按时交付"), ("  ", None)])
async def test_release_reason_is_consistent_in_panel_and_request(agent, reason, expected):
    client, model, stub = agent
    stub.task.update(
        status="IN_PROGRESS",
        providerId=202,
        negotiations=[{"id": 7, "initiatorId": 202, "status": "PENDING", "reason": "时间冲突"}],
    )
    path = "/tasks/69/negotiations/7/decision"
    stub.routes["POST", path] = {"id": 7, "status": "REJECTED"}
    thread = await create_thread(client)
    model.enqueue(
        tool_call(
            "handle_task_release",
            {"task_id": 69, "negotiation_id": 7, "action": "REJECT", "rejection_reason": reason},
        )
    )
    _, events = await run(client, thread, "拒绝解除")
    detail = await client.get(f"{PREFIX}/threads/{thread}", headers=auth_headers())
    locked = detail.json()["data"]["pendingApproval"]["summary"]
    assert locked.get("rejectionReason") == expected
    await run(client, thread, resume=approval(events))
    writes = [body for method, url, body, _ in stub.calls if url == path]
    assert len(writes) == 1 and writes[0].get("rejectionReason") == expected


async def test_account_setting_applies_to_next_call_and_keeps_pending_decision(agent):
    client, model, stub = agent
    stub.save(100, task_fields())
    thread = await create_thread(client, draftId=100, draftVersion=1)
    model.enqueue(tool_call("publish_task", {}, "waiting"))
    _, events = await run(client, thread, "发布")
    response = await client.patch(
        f"{PREFIX}/settings", headers=auth_headers(), json={"confirmImportantActions": False}
    )
    assert response.status_code == 200
    try:
        blocked, _ = await run(client, thread, "已经关闭确认了")
        assert blocked.status_code == 409
        await run(client, thread, resume=approval(events, "reject"))
        assert not stub.publish_requests
        model.enqueue(tool_call("publish_task", {}, "delegated"))
        _, direct = await run(client, thread, "直接发")
        assert direct[-1]["outcome"]["type"] == "success", direct
        assert len(stub.publish_requests) == 1
        assert (await thread_detail(client, thread))["pendingInterrupts"] == []
    finally:
        await client.patch(
            f"{PREFIX}/settings", headers=auth_headers(), json={"confirmImportantActions": True}
        )
    model.enqueue(tool_call("cancel_task", {"task_id": 69}, "again"))
    _, next_action = await run(client, thread, "取消任务")
    approval(next_action)


async def test_independent_approvals_do_not_block_reads_or_authorize_siblings(agent):
    client, model, stub = agent
    for draft_id in (100, 101):
        stub.save(draft_id, task_fields())
    thread = await create_thread(client)
    model.enqueue(
        AIMessage(
            content="",
            tool_calls=[
                {"name": "delete_task_draft", "args": {"draft_id": 100}, "id": "first"},
                {"name": "delete_task_draft", "args": {"draft_id": 101}, "id": "second"},
                {"name": "get_task_detail", "args": {"task_id": 69}, "id": "third"},
            ],
        )
    )
    _, events = await run(client, thread, "查看任务并删除这两份草稿")
    assert any(call[:2] == ("GET", "/tasks/69") for call in stub.calls)
    pending = (await thread_detail(client, thread))["pendingInterrupts"]
    assert len(pending) == len(events[-1]["outcome"]["interrupts"]) == 2
    assert {item["approval"]["summary"]["draftId"] for item in pending} == {100, 101}
    first, second = sorted(pending, key=lambda item: item["approval"]["summary"]["draftId"])

    def decide(item, decision):
        return [
            {
                "interruptId": item["interruptId"],
                "status": "resolved",
                "payload": {"approvalId": item["approvalId"], "decisions": [{"type": decision}]},
            }
        ]

    swapped = decide(first, "approve")
    swapped[0]["interruptId"] = second["interruptId"]
    assert (await run(client, thread, resume=swapped))[0].status_code == 409
    _, partial = await run(client, thread, resume=decide(second, "approve"))
    assert partial[-1]["outcome"]["type"] == "interrupt", partial
    assert set(stub.drafts) == {100}
    assert (await thread_detail(client, thread))["pendingInterrupts"] == [first]
    _, done = await run(client, thread, resume=decide(first, "reject"))
    assert done[-1]["outcome"]["type"] == "success", done
    assert set(stub.drafts) == {100}
    assert sum(call[0] == "DELETE" for call in stub.calls) == 1
