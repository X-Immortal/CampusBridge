import json

import pytest
from core_data import application, candidate, error_response, negotiation
from langchain_core.messages import AIMessage, ToolMessage
from scripted import (
    PREFIX,
    BusinessStub,
    ScriptedModel,
    app_with_model,
    approval,
    create_thread,
    finished,
    http_client,
    run,
    task_fields,
    thread_detail,
    tool_call,
)
from support import auth_headers, business_id

from campusbridge_agent.clients.generated.models.error_response_code import ErrorResponseCode


async def test_publish_after_restart_uses_displayed_content_with_fresh_credentials(settings):
    model, stub = ScriptedModel(), BusinessStub()
    fields = {**task_fields(), "routeHint": "取件口令三七"}
    stub.save(business_id(100), fields)
    model.enqueue(
        tool_call(
            "publish_task_draft",
            {"draftId": business_id(100), "draftVersion": 1, **fields, "rewardAmount": 15},
            "post",
        )
    )
    app = app_with_model(settings, model, stub)
    async with app.router.lifespan_context(app), http_client(app) as client:
        thread = await create_thread(client)
        _, start = await run(client, thread, "报酬加五元并发布")
        panel = start[-1]["outcome"]["interrupts"][0]["metadata"]
        assert (
            panel["summary"]["draftId"] == business_id(100)
            and panel["summary"]["draftVersion"] == 1
        )
        assert panel["summary"]["routeHint"] == fields["routeHint"]
        assert "冻结 15 积分" in panel["riskSummary"]
        assert panel["target"] == {
            "type": "draft",
            "draftId": business_id(100),
            "label": fields["title"],
        }
        assert [c[:2] for c in stub.calls] == [("GET", f"/task-drafts/{business_id(100)}")]
        stub.calls.clear()

    app = app_with_model(settings, model, stub)
    async with app.router.lifespan_context(app), http_client(app) as client:
        history = await thread_detail(client, thread)
        history_panel = history["pendingInterrupts"][0]["approval"]
        assert history_panel["target"] == panel["target"]
        assert history_panel["summary"] == panel["summary"]
        assert history_panel["toolCallId"] == panel["toolCallId"] == "post"
        consent = approval(start)
        denied, _ = await run(
            client, thread, resume=consent, headers=auth_headers(business_id(102))
        )
        assert denied.status_code == 404 and not stub.calls
        other = await create_thread(client)
        assert (await run(client, other, resume=consent))[0].status_code == 409
        headers = auth_headers(sid="refreshed")
        _, end = await run(client, thread, resume=consent, headers=headers)
        assert finished(end), end
        assert (await run(client, thread, resume=consent))[0].status_code == 409
        ((method, path, sent, bearer),) = stub.calls
        assert (method, path) == ("POST", f"/task-drafts/{business_id(100)}/publish")
        assert bearer == headers["Authorization"]
        assert sent["rewardAmount"] == 15 and sent["routeHint"] == fields["routeHint"]
        assert fields["routeHint"] not in sent["description"]
        history = await thread_detail(client, thread)
        assert not history["pendingInterrupts"]
        call, decision, receipt = [
            item for item in history["timeline"] if item.get("toolCallId") == "post"
        ]
        assert call["arguments"]["draftId"] == business_id(100)
        assert decision["approval"] == history_panel
        assert decision["decision"] == "approve"
        assert receipt["status"] == "success" and json.loads(receipt["content"])[
            "id"
        ] == business_id(69)


async def test_rejection_is_a_decision_and_new_call_can_change_target(agent):
    client, model, stub = agent
    thread = await create_thread(client)
    first = {"taskId": business_id(69), "applicationId": business_id(7), "termsVersion": 3}
    second = {**first, "applicationId": business_id(8)}
    stub.routes["GET", f"/tasks/{business_id(69)}/applications"] = [
        candidate(business_id(7), business_id(202), "小桥", "明天到"),
        candidate(business_id(8), business_id(203), "小舟", "马上出发"),
    ]
    stub.routes["POST", f"/tasks/{business_id(69)}/applications/{business_id(8)}/accept"] = (
        application(business_id(8), business_id(203), "马上出发", accepted=True)
    )
    model.enqueue(tool_call("select_task_applicant", first, "first"))
    _, asked = await run(
        client, thread, f"选[甲](cb://application/{business_id(69)}/{business_id(7)})"
    )
    _, declined = await run(client, thread, resume=approval(asked, "reject"))
    assert [c[:2] for c in stub.calls] == [("GET", f"/tasks/{business_id(69)}/applications")]
    stub.calls.clear()
    assert not any(e["type"] == "TOOL_CALL_RESULT" for e in declined)
    assert any(isinstance(m, ToolMessage) and "REJECTED" in m.text for m in model.calls[-1])
    model.enqueue(tool_call("select_task_applicant", second, "second"))
    _, new = await run(
        client, thread, f"把[甲](cb://application/{business_id(69)}/{business_id(7)})改成乙"
    )
    pending = new[-1]["outcome"]["interrupts"][0]["metadata"]
    assert pending["summary"] == {
        "taskId": business_id(69),
        "applicationId": business_id(8),
        "termsVersion": 3,
    }
    assert (await run(client, thread, resume=approval(asked)))[0].status_code == 409
    assert pending["target"] == {
        "type": "application",
        "taskId": business_id(69),
        "applicationId": business_id(8),
        "label": "小舟 · 申请",
    }
    assert [c[:2] for c in stub.calls] == [("GET", f"/tasks/{business_id(69)}/applications")]
    stub.calls.clear()
    _, final = await run(client, thread, resume=approval(new))
    assert finished(final)
    assert [c[:3] for c in stub.calls] == [
        (
            "POST",
            f"/tasks/{business_id(69)}/applications/{business_id(8)}/accept",
            {"termsVersion": 3},
        )
    ]
    history = (await thread_detail(client, thread))["timeline"]
    assert [(m["toolCallId"], m["decision"]) for m in history if m["kind"] == "decision"] == [
        ("first", "reject"),
        ("second", "approve"),
    ]


async def test_edit_task_distinguishes_current_target_from_proposed_title(agent):
    client, model, stub = agent
    fields = {**task_fields(), "title": "新标题", "location": "北门", "routeHint": "交接处蓝色箱子"}
    thread = await create_thread(client)
    model.enqueue(tool_call("edit_task", {"taskId": business_id(69), "termsVersion": 3, **fields}))
    _, events = await run(client, thread, "取件位置改成北门")
    panel = events[-1]["outcome"]["interrupts"][0]["metadata"]
    assert panel["target"] == {
        "type": "task",
        "taskId": business_id(69),
        "label": stub.task["title"],
    }
    assert panel["summary"]["title"] == "新标题"
    assert [c[:2] for c in stub.calls] == [("GET", f"/tasks/{business_id(69)}")]
    stub.calls.clear()
    _, done = await run(client, thread, resume=approval(events))
    assert finished(done)
    ((method, path, sent, _),) = stub.calls
    assert (method, path) == ("PUT", f"/tasks/{business_id(69)}")
    assert sent["termsVersion"] == 3
    assert sent["routeHint"] == fields["routeHint"]
    assert sent["location"] == "北门" and set(sent) == set(fields) | {"termsVersion"}


async def test_proof_replacement_is_decided_by_business_api(agent):
    client, model, stub = agent
    thread = await create_thread(client)
    stub.routes["POST", f"/tasks/{business_id(69)}/completion/confirm"] = error_response(
        409, ErrorResponseCode.TASK_STATE_CONFLICT, "当前任务状态不允许此操作"
    )
    model.enqueue(
        tool_call("confirm_completion", {"taskId": business_id(69), "proofId": business_id(41)})
    )
    _, panel = await run(
        client,
        thread,
        f"按刚才的说明验收[凭证](cb://proof/{business_id(69)}/{business_id(42)})",
    )
    assert panel[-1]["outcome"]["interrupts"][0]["metadata"]["summary"]["proofId"] == business_id(
        41
    )
    target = panel[-1]["outcome"]["interrupts"][0]["metadata"]["target"]
    assert target["type"] == "proof" and target["proofId"] == business_id(41)
    _, events = await run(client, thread, resume=approval(panel))
    assert [c[:3] for c in stub.calls] == [
        ("GET", f"/tasks/{business_id(69)}", {}),
        ("POST", f"/tasks/{business_id(69)}/completion/confirm", {"proofId": business_id(41)}),
    ]
    for output in (events, model.calls[-1]):
        assert "TASK_STATE_CONFLICT" in str(output) and "当前任务状态不允许此操作" in str(output)


async def test_approval_accepts_only_a_single_decision_for_the_pending_call(agent):
    client, model, stub = agent
    thread = await create_thread(client)
    model.enqueue(tool_call("cancel_task", {"taskId": business_id(69)}))
    _, events = await run(client, thread, "取消任务")
    item = events[-1]["outcome"]["interrupts"][0]
    schema = item["responseSchema"]
    assert list(schema["properties"]) == schema["required"] == ["type"]
    assert schema["additionalProperties"] is False
    for payload in [
        {"type": "approve", "taskId": business_id(70)},
        {
            "type": "approve",
            "target": {"type": "task", "taskId": business_id(70), "label": "另一条任务"},
        },
        {"type": "edit"},
        {},
    ]:
        consent = approval(events)
        consent[0]["payload"] = payload
        response, _ = await run(client, thread, resume=consent)
        assert response.status_code == 400
    cancelled = approval(events)
    cancelled[0]["status"] = "cancelled"
    assert (await run(client, thread, resume=cancelled))[0].status_code == 400
    assert [c[:2] for c in stub.calls] == [("GET", f"/tasks/{business_id(69)}")]
    await run(client, thread, resume=approval(events, decision="reject"))


@pytest.mark.parametrize(
    "action, initiator, status",
    [("ACCEPT", 202, "ACCEPTED"), ("REJECT", 202, "REJECTED"), ("WITHDRAW", 101, "WITHDRAWN")],
)
async def test_each_release_decision_requires_approval(agent, action, initiator, status):
    client, model, stub = agent
    path = f"/tasks/{business_id(69)}/negotiations/{business_id(7)}/decision"
    handled = {
        **negotiation(business_id(7), business_id(initiator)),
        "status": status,
        "handledAt": "2026-12-12T09:20:00+08:00",
        "handlerId": business_id(101),
        "rejectionReason": "仍需交付" if action == "REJECT" else None,
    }
    stub.routes["POST", path] = handled
    thread = await create_thread(client)
    args = {"taskId": business_id(69), "negotiationId": business_id(7), "action": action}
    body = {"action": action}
    if action == "REJECT":
        body["rejectionReason"] = args["rejectionReason"] = "仍需交付"
    model.enqueue(tool_call("handle_task_release", args))
    _, events = await run(client, thread, "处理解除申请")
    assert [c[:2] for c in stub.calls] == [("GET", f"/tasks/{business_id(69)}")]
    summary = events[-1]["outcome"]["interrupts"][0]["metadata"]
    assert summary["summary"]["negotiationId"] == business_id(7)
    assert summary["target"]["type"] == "negotiation" and summary["target"][
        "negotiationId"
    ] == business_id(7)
    assert ("退回" in summary["riskSummary"]) == (action == "ACCEPT")
    _, done = await run(client, thread, resume=approval(events))
    assert [sent for _, url, sent, _ in stub.calls if url == path] == [body]
    result = next(json.loads(e["content"]) for e in done if e["type"] == "TOOL_CALL_RESULT")
    assert result == {
        **handled,
        "taskId": business_id(69),
        "uri": f"cb://negotiation/{business_id(69)}/{business_id(7)}",
    }


async def test_invalid_write_fields_do_not_open_an_approval(agent):
    client, model, stub = agent
    thread = await create_thread(client)
    for name, args in [
        ("submit_task_application", {"taskId": business_id(69), "message": "", "termsVersion": 3}),
        ("submit_completion_proof", {"taskId": business_id(69), "description": "甲" * 1001}),
        ("open_task_dispute", {"taskId": business_id(69), "reason": ""}),
        ("submit_fulfillment_review", {"taskId": business_id(69), "rating": 6}),
        ("extend_task_deadline", {"taskId": business_id(69), "deliveryDeadline": 1780000000}),
        ("publish_task_draft", {**task_fields(), "draftId": business_id(81)}),
        ("reject_completion", {"taskId": business_id(69), "proofId": business_id(42)}),
        ("add_dispute_evidence", {"note": "补充举证"}),
        ("reply_to_post", {"content": "下周可以"}),
        ("cancel_task", {"taskId": business_id(69), "unexpected": True}),
    ]:
        model.enqueue(tool_call(name, args, name))
        _, events = await run(client, thread, "提交")
        assert finished(events)
        assert [e["toolCallId"] for e in events if e["type"] == "TOOL_CALL_RESULT"] == [name]
        assert "VALIDATION_FAILED" in str(events)
    assert not stub.calls


async def test_thread_mode_applies_to_next_call_and_keeps_pending_decision(agent):
    client, model, stub = agent
    stub.save(business_id(100), task_fields())
    thread = await create_thread(client)
    model.enqueue(
        tool_call(
            "publish_task_draft",
            {"draftId": business_id(100), "draftVersion": 1, **task_fields()},
            "waiting",
        )
    )
    _, events = await run(client, thread, "发布")
    response = await client.patch(
        f"{PREFIX}/threads/{thread}",
        headers=auth_headers(),
        json={"confirmImportantActions": False},
    )
    assert response.status_code == 200
    (pending,) = (await thread_detail(client, thread))["pendingInterrupts"]
    assert pending["interruptId"] == events[-1]["outcome"]["interrupts"][0]["id"]
    _, done = await run(client, thread, "同意")
    assert finished(done) and not stub.publish_requests
    rows = (await thread_detail(client, thread))["timeline"]
    (decision,) = [item for item in rows if item["kind"] == "decision"]
    assert decision["decision"] == "reject" and decision["toolCallId"] == "waiting"
    model.enqueue(
        tool_call(
            "publish_task_draft",
            {"draftId": business_id(100), "draftVersion": 1, **task_fields()},
            "delegated",
        )
    )
    _, direct = await run(client, thread, "直接发")
    assert finished(direct), direct
    assert len(stub.publish_requests) == 1
    assert (await thread_detail(client, thread))["pendingInterrupts"] == []
    other = await create_thread(client)
    model.enqueue(tool_call("cancel_task", {"taskId": business_id(69)}, "separate"))
    _, independent = await run(client, other, "取消任务")
    approval(independent)
    assert (await thread_detail(client, thread))["confirmImportantActions"] is False
    await client.patch(
        f"{PREFIX}/threads/{thread}", headers=auth_headers(), json={"confirmImportantActions": True}
    )
    model.enqueue(tool_call("cancel_task", {"taskId": business_id(69)}, "again"))
    _, next_action = await run(client, thread, "取消任务")
    approval(next_action)


async def test_independent_approvals_do_not_block_reads_or_authorize_siblings(agent):
    client, model, stub = agent
    for draft_id in (business_id(100), business_id(101)):
        stub.save(draft_id, task_fields())
    thread = await create_thread(client)
    model.enqueue(
        AIMessage(
            content="",
            tool_calls=[
                {
                    "name": "delete_task_draft",
                    "args": {"draftId": business_id(100), "draftVersion": 1},
                    "id": "first",
                },
                {
                    "name": "delete_task_draft",
                    "args": {"draftId": business_id(101), "draftVersion": 1},
                    "id": "second",
                },
                {"name": "get_task_detail", "args": {"taskId": business_id(69)}, "id": "third"},
            ],
        )
    )
    _, events = await run(client, thread, "查看任务并删除这两份草稿")
    assert any(call[:2] == ("GET", f"/tasks/{business_id(69)}") for call in stub.calls)
    pending = (await thread_detail(client, thread))["pendingInterrupts"]
    assert len(pending) == len(events[-1]["outcome"]["interrupts"]) == 2
    assert {item["approval"]["summary"]["draftId"] for item in pending} == {
        business_id(100),
        business_id(101),
    }
    first, second = sorted(pending, key=lambda item: item["approval"]["summary"]["draftId"])

    def decide(item, decision):
        return [
            {
                "interruptId": item["interruptId"],
                "status": "resolved",
                "payload": {"type": decision},
            }
        ]

    both = decide(first, "approve") + decide(second, "approve")
    assert (await run(client, thread, resume=both))[0].status_code == 400
    changed = await client.patch(
        f"{PREFIX}/threads/{thread}",
        headers=auth_headers(),
        json={"confirmImportantActions": False},
    )
    assert changed.status_code == 200
    _, partial = await run(client, thread, resume=decide(second, "approve"))
    assert partial[-1]["outcome"]["type"] == "interrupt", partial
    assert set(stub.drafts) == {business_id(100)}
    assert (await thread_detail(client, thread))["pendingInterrupts"] == [first]
    assert (await run(client, thread, resume=decide(second, "approve")))[0].status_code == 409
    _, done = await run(client, thread, resume=decide(first, "reject"))
    assert finished(done), done
    assert set(stub.drafts) == {business_id(100)}
    assert sum(call[0] == "DELETE" for call in stub.calls) == 1
    assert sorted(path for method, path, *_ in stub.calls if method == "GET") == [
        f"/task-drafts/{business_id(100)}",
        f"/task-drafts/{business_id(101)}",
        f"/tasks/{business_id(69)}",
    ]
    detail = await thread_detail(client, thread)
    assert not detail["pendingInterrupts"]
    decisions = {
        i["toolCallId"]: i["decision"] for i in detail["timeline"] if i["kind"] == "decision"
    }
    assert decisions == {"first": "reject", "second": "approve"}
    results = {
        i["toolCallId"]: i["status"] for i in detail["timeline"] if i["kind"] == "tool_result"
    }
    assert results == {"second": "success", "third": "success"}
    for stream, calls in ((events, ["third"]), (partial, ["second"]), (done, [])):
        assert [e["toolCallId"] for e in stream if e["type"] == "TOOL_CALL_RESULT"] == calls


async def test_cancel_target_uses_business_title_and_survives_rename(agent):
    client, model, stub = agent
    thread = await create_thread(client)
    model.enqueue(tool_call("cancel_task", {"taskId": business_id(69)}, "cancel"))
    _, events = await run(client, thread, f"取消[别的名字](cb://task/{business_id(69)})")
    target = {"type": "task", "taskId": business_id(69), "label": stub.task["title"]}
    assert events[-1]["outcome"]["interrupts"][0]["metadata"]["target"] == target
    stub.task["title"] = "改名后的任务"
    assert (await thread_detail(client, thread))["pendingInterrupts"][0]["approval"][
        "target"
    ] == target
    _, done = await run(client, thread, resume=approval(events, "reject"))
    assert finished(done)
    history = (await thread_detail(client, thread))["timeline"]
    (decision,) = [item for item in history if item["kind"] == "decision"]
    assert decision["approval"]["target"] == target
    assert [c[:2] for c in stub.calls] == [("GET", f"/tasks/{business_id(69)}")]


@pytest.mark.parametrize("status", [401, 404])
async def test_target_lookup_respects_authentication_and_missing_records(agent, status):
    client, model, stub = agent
    thread = await create_thread(client)
    code = (
        ErrorResponseCode.AUTHENTICATION_REQUIRED
        if status == 401
        else ErrorResponseCode.TASK_NOT_FOUND
    )
    stub.routes["GET", f"/tasks/{business_id(144)}"] = error_response(status, code, "无法读取任务")
    model.enqueue(tool_call("cancel_task", {"taskId": business_id(144)}, "cancel"))
    _, events = await run(client, thread, "取消任务")
    if status == 401:
        assert events[-1]["code"] == "AUTHENTICATION_REQUIRED"
        assert not (await thread_detail(client, thread))["pendingInterrupts"]
    else:
        panel = events[-1]["outcome"]["interrupts"][0]["metadata"]
        assert panel["target"] == {"type": "task", "taskId": business_id(144), "label": "任务"}
    assert [c[:2] for c in stub.calls] == [("GET", f"/tasks/{business_id(144)}")]
