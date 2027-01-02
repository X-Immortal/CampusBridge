import json
from collections import Counter

import httpx2
import pytest
from core_data import envelope, error_response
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
    question_call,
    run,
    task_fields,
    thread_detail,
    tool_call,
)
from support import auth_headers, business_id

from campusbridge_agent.clients.generated.models.error_response_code import ErrorResponseCode


async def test_lost_write_response_does_not_constrain_the_next_call(settings):
    class LostResponse(BusinessStub):
        async def respond(self, request):
            result = await super().respond(request)
            if len(self.calls) == 1:
                raise httpx2.ReadTimeout("response lost")
            return result

    model, stub = ScriptedModel(), LostResponse()
    app = app_with_model(settings, model, stub)
    async with app.router.lifespan_context(app), http_client(app) as client:
        thread = await create_thread(client)
        fields = {"title": "取快递"}
        model.enqueue(
            tool_call("create_task_draft", fields, "first"),
            tool_call("create_task_draft", {"title": "还图书"}, "another"),
            tool_call("create_task_draft", fields, "same"),
        )
        _, events = await run(client, thread, "帮我分别存下三份草稿")
        assert finished(events), events
        assert [d["title"] for d in stub.drafts.values()] == ["取快递", "还图书", "取快递"]
        assert [c[0] for c in stub.calls] == ["POST"] * 3
        history = (await thread_detail(client, thread))["timeline"]
        receipts = [r for r in history if r["kind"] == "tool_result"]
        assert [r["toolCallId"] for r in receipts] == ["first", "another", "same"]
        live = [e for e in events if e["type"] == "TOOL_CALL_RESULT"]
        assert (
            [e["metadata"]["status"] for e in live]
            == [r["status"] for r in receipts]
            == [
                "error",
                "success",
                "success",
            ]
        )
        assert [(e["toolCallId"], e["content"]) for e in live] == [
            (r["toolCallId"], r["content"]) for r in receipts
        ]
        failed = json.loads(receipts[0]["content"])
        assert failed["outcome"] == "unknown"
        assert "可能已生效" in failed["message"] and "建议查询" in failed["message"]
        assert failed["message"] in str(model.calls[1])
        assert [json.loads(r["content"])["id"] for r in receipts[1:]] == [
            business_id(101),
            business_id(102),
        ]


@pytest.mark.parametrize(
    "failure",
    [
        httpx2.ConnectTimeout("connection failed"),
        error_response(409, ErrorResponseCode.TASK_STATE_CONFLICT, "当前任务状态不允许此操作"),
        httpx2.Response(502),
    ],
)
async def test_approved_call_reports_connection_rejection_or_uncertainty(agent, failure):
    client, model, stub = agent
    path = f"/tasks/{business_id(69)}/cancel"
    stub.routes["POST", path] = failure
    thread = await create_thread(client)
    model.enqueue(tool_call("cancel_task", {"taskId": business_id(69)}, "cancel"))
    _, panel = await run(client, thread, "取消任务")
    _, done = await run(client, thread, resume=approval(panel))
    assert finished(done)
    (message,) = [m for m in model.calls[-1] if isinstance(m, ToolMessage)]
    result = json.loads(message.text)
    assert message.status == "error"
    (receipt,) = [e for e in done if e["type"] == "TOOL_CALL_RESULT"]
    assert receipt["metadata"]["status"] == "error"
    assert receipt["toolCallId"] == "cancel" and json.loads(receipt["content"]) == result
    if isinstance(failure, httpx2.ConnectTimeout):
        assert result["code"] == "SERVICE_UNAVAILABLE" and "outcome" not in result
    elif failure.status_code == 409:
        assert result["code"] == "TASK_STATE_CONFLICT" and "outcome" not in result
        assert result["errors"] == []
    else:
        assert result["outcome"] == "unknown"
    assert [c[:2] for c in stub.calls] == [("GET", f"/tasks/{business_id(69)}"), ("POST", path)]
    assert not (await thread_detail(client, thread))["pendingInterrupts"]


@pytest.mark.parametrize(
    "payload",
    [
        {key: value for key, value in envelope(None).items() if key != "data"},
        envelope(None),
        envelope({"id": business_id(69)}),
    ],
    ids=["missing-data", "null-data", "incomplete-object"],
)
async def test_incomplete_write_response_reports_uncertainty(agent, payload):
    client, model, stub = agent
    stub.routes["POST", "/task-drafts"] = httpx2.Response(201, json=payload)
    thread = await create_thread(client)
    model.enqueue(tool_call("create_task_draft", {"title": "代取快递"}, "draft"))
    _, events = await run(client, thread, "先帮我存为草稿")
    (result,) = [json.loads(e["content"]) for e in events if e["type"] == "TOOL_CALL_RESULT"]
    (message,) = [m for m in model.calls[-1] if isinstance(m, ToolMessage)]
    assert message.status == "error" and json.loads(message.text) == result
    assert result["code"] == "BUSINESS_API_INVALID_RESPONSE"
    assert result["outcome"] == "unknown" and "可能已生效" in result["message"]
    assert len(stub.calls) == 1


async def test_delegated_calls_do_not_prepare_confirmations(agent, monkeypatch):
    client, model, stub = agent
    thread = await create_thread(client, confirmImportantActions=False)

    def unexpected(*args, **kwargs):
        raise AssertionError("Unexpected approval for a delegated tool")

    monkeypatch.setattr("campusbridge_agent.harness.approval.approval_detail", unexpected)
    args = task_fields()
    model.enqueue(tool_call("publish_task", args, "one"), tool_call("publish_task", args, "two"))
    _, events = await run(client, thread, "按相同内容各发一份")
    assert finished(events), events
    assert [c[:2] for c in stub.calls] == [("POST", "/tasks"), ("POST", "/tasks")]
    history = (await thread_detail(client, thread))["timeline"]
    assert not any(m["kind"] == "decision" for m in history)


def assert_paired_tool_messages(messages):
    calls = [call["id"] for m in messages if isinstance(m, AIMessage) for call in m.tool_calls]
    results = [m.tool_call_id for m in messages if isinstance(m, ToolMessage)]
    assert Counter(calls) == Counter(results)


async def test_unapproved_call_reports_authentication_from_status(agent):
    client, model, stub = agent
    thread = await create_thread(client)
    stub.routes["GET", f"/task-drafts/{business_id(7)}"] = error_response(
        401, ErrorResponseCode.AUTHENTICATION_REQUIRED, "请重新登录"
    )
    model.enqueue(tool_call("get_task_draft", {"draftId": business_id(7)}))
    _, events = await run(client, thread, "查看草稿")
    assert events[-1]["type"] == "RUN_ERROR"
    assert events[-1]["code"] == "AUTHENTICATION_REQUIRED"
    del stub.routes["GET", f"/task-drafts/{business_id(7)}"]
    model.enqueue(tool_call("get_task_detail", {"taskId": business_id(69)}, "new-read"))
    _, done = await run(
        client, thread, forwardedProps={"continue": True}, headers=auth_headers(sid="refreshed")
    )
    assert finished(done), done[-1]
    assert_paired_tool_messages(model.calls[-2])
    assert any(
        m.tool_call_id == "new-read" and business_id(69) in m.text
        for m in model.calls[-1]
        if isinstance(m, ToolMessage)
    )


async def test_401_with_a_truncated_body_stops_after_the_approved_call(agent):
    class InterruptedBody(httpx2.AsyncByteStream):
        async def __aiter__(self):
            yield b'{"code":'
            raise httpx2.ReadError("connection lost")

    client, model, stub = agent
    stub.routes["POST", "/tasks"] = httpx2.Response(401, stream=InterruptedBody())
    thread = await create_thread(client)
    model.enqueue(tool_call("publish_task", task_fields(), "publish"))
    _, panel = await run(client, thread, "发布任务")
    _, events = await run(client, thread, resume=approval(panel))
    assert events[-1]["code"] == "AUTHENTICATION_REQUIRED"
    assert len(model.calls) == len(stub.calls) == 1
    (receipt,) = [json.loads(e["content"]) for e in events if e["type"] == "TOOL_CALL_RESULT"]
    assert receipt["code"] == "AUTHENTICATION_REQUIRED" and "outcome" not in receipt


async def test_approved_write_401_records_error_and_continue_reasons_again(agent):
    client, model, stub = agent
    thread = await create_thread(client)
    fields = task_fields()
    stub.save(business_id(7), fields)
    stub.expire_publishes = 1
    args = {**fields, "draftId": business_id(7), "draftVersion": 1}
    model.enqueue(tool_call("publish_task_draft", args, "first"))
    _, start = await run(client, thread, "发出去")
    _, failed = await run(client, thread, resume=approval(start))
    assert failed[-1]["code"] == "AUTHENTICATION_REQUIRED", failed
    assert failed[-1]["type"] == "RUN_ERROR"
    assert len(model.calls) == 1
    assert not (await thread_detail(client, thread))["pendingInterrupts"]
    refreshed = auth_headers(sid="renewed")
    model.enqueue(tool_call("publish_task_draft", args, "new"))
    _, next_panel = await run(client, thread, forwardedProps={"continue": True}, headers=refreshed)
    assert_paired_tool_messages(model.calls[-1])
    assert next_panel[-1]["outcome"]["interrupts"][0]["toolCallId"] == "new"
    assert len(stub.publish_requests) == 1
    _, done = await run(client, thread, resume=approval(next_panel), headers=refreshed)
    assert finished(done), done
    assert len(stub.publish_requests) == 2 and not stub.drafts


@pytest.mark.parametrize("serial", [False, True])
async def test_expired_approval_closes_all_waiting_calls_and_releases_canvas(settings, serial):
    model, stub = ScriptedModel(), BusinessStub()
    stub.routes["POST", "/tasks"] = error_response(
        401, ErrorResponseCode.AUTHENTICATION_REQUIRED, "请重新登录"
    )
    app = app_with_model(settings, model, stub)
    async with app.router.lifespan_context(app), http_client(app) as client:
        if serial:
            graph = app.state.services.graph
            graph.config = {**(graph.config or {}), "max_concurrency": 1}
        thread = await create_thread(client)
        canvas = {
            "title": "备忘",
            "summary": "记录待办事项。",
            "components": [{"id": "root", "component": "Text", "text": "备忘"}],
        }
        calls = [
            tool_call("publish_task", task_fields(), "publish"),
            question_call("where"),
            tool_call("cancel_task", {"taskId": business_id(69)}, "cancel"),
            tool_call("open_canvas", canvas, "open"),
        ]
        model.enqueue(AIMessage(content="", tool_calls=[c.tool_calls[0] for c in calls]))
        _, panel = await run(client, thread, "发布并整理备忘")
        assert len(panel[-1]["outcome"]["interrupts"]) == 3
        _, events = await run(client, thread, resume=approval(panel))
        assert events[-1]["type"] == "RUN_ERROR"
        assert events[-1]["code"] == "AUTHENTICATION_REQUIRED"
        assert len(model.calls) == 1
        assert [call[:2] for call in stub.calls] == [
            ("GET", f"/tasks/{business_id(69)}"),
            ("POST", "/tasks"),
        ]

        detail = await thread_detail(client, thread)
        assert detail["executionState"] == "idle" and not detail["pendingInterrupts"]
        (card,) = [item for item in detail["timeline"] if item["kind"] == "question"]
        assert card["status"] == "cancelled"
        (decision,) = [item for item in detail["timeline"] if item["kind"] == "decision"]
        assert decision["toolCallId"] == "publish" and decision["decision"] == "approve"
        refreshed = auth_headers(sid="renewed")
        saved = await client.patch(
            f"{PREFIX}/threads/{thread}/canvases/{detail['activeCanvas']['surfaceId']}",
            json={"revision": 1, "open": False},
            headers=refreshed,
        )
        assert saved.status_code == 200, saved.text
        _, done = await run(client, thread, forwardedProps={"continue": True}, headers=refreshed)
        assert finished(done)
        assert_paired_tool_messages(model.calls[-1])
        assert len(stub.calls) == 2


async def test_empty_reviews_return_a_structured_result(agent):
    client, model, stub = agent
    stub.routes["GET", f"/tasks/{business_id(69)}/reviews"] = []
    thread = await create_thread(client)
    model.enqueue(tool_call("get_task_reviews", {"taskId": business_id(69)}))
    await run(client, thread, "查看评价")
    result = next(m for m in model.calls[-1] if isinstance(m, ToolMessage))
    assert json.loads(result.text) == []
