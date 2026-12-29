import json

import pytest
from langchain_core.messages import AIMessage
from scripted import (
    PREFIX,
    answer,
    approval,
    clarify,
    create_thread,
    run,
    task_fields,
    thread_detail,
    tool_call,
)
from support import auth_headers


def action(**context):
    return {
        "userAction": {
            "name": "select",
            "surfaceId": "cards",
            "sourceComponentId": "root",
            "context": context,
        }
    }


async def test_parallel_draft_reads_compare_without_changing_selection(agent):
    client, model, stub = agent
    for draft_id in (100, 101, 102):
        stub.save(draft_id, task_fields())
    thread = await create_thread(client, draftId=100)
    model.enqueue(
        AIMessage(
            content="",
            tool_calls=[
                {"name": "get_task_draft", "args": {"draft_id": draft_id}, "id": f"read{draft_id}"}
                for draft_id in (101, 102)
            ],
        )
    )
    _, events = await run(client, thread, "比较这两份草稿")
    assert events[-1]["type"] == "RUN_FINISHED"
    assert {
        json.loads(e["content"])["draftId"] for e in events if e["type"] == "TOOL_CALL_RESULT"
    } == {101, 102}
    assert (await thread_detail(client, thread))["activeDraftId"] == 100
    model.enqueue(tool_call("get_task_draft", {"draft_id": 102}))
    _, events = await run(client, thread, "选第二份")
    assert events[-1]["type"] == "RUN_FINISHED"
    assert (await thread_detail(client, thread))["activeDraftId"] == 102


async def test_parallel_identical_saves_write_a_single_draft(agent):
    client, model, stub = agent
    thread = await create_thread(client)
    model.enqueue(
        AIMessage(
            content="",
            tool_calls=[
                {
                    "name": "save_task_draft",
                    "args": {"fields": {"title": "保存一次"}},
                    "id": call_id,
                }
                for call_id in ("first", "second")
            ],
        )
    )
    _, events = await run(client, thread, "保存草稿")
    assert events[-1]["outcome"]["type"] == "success"
    assert sum(method == "POST" for method, *_ in stub.calls) == 1
    assert "WRITE_ALREADY_ATTEMPTED" in str(events)


@pytest.mark.parametrize("other", ["get_task_draft", "copy_task_to_draft", "save_task_draft"])
async def test_parallel_draft_calls_keep_results_and_allow_independent_writes(agent, other):
    client, model, stub = agent
    stub.save(99, task_fields())
    stub.task["status"] = "COMPLETED"
    thread = await create_thread(client)
    args = {
        "get_task_draft": {"draft_id": 99},
        "copy_task_to_draft": {"task_id": 69},
        "save_task_draft": {"fields": {"title": "第二份"}},
    }
    model.enqueue(
        AIMessage(
            content="",
            tool_calls=[
                {"name": "save_task_draft", "args": {"fields": {"title": "第一份"}}, "id": "first"},
                {"name": other, "args": args[other], "id": "other"},
            ],
        )
    )
    _, events = await run(client, thread, "把这两件事一起办了")
    assert events[-1]["outcome"]["type"] == "success", events
    results = [json.loads(e["content"]) for e in events if e["type"] == "TOOL_CALL_RESULT"]
    assert len({r["draftId"] for r in results}) == 2
    assert len(stub.drafts) == (2 if other == "get_task_draft" else 3)
    assert (await thread_detail(client, thread))["activeDraftId"] is None


async def test_save_as_creates_a_new_draft_without_overwriting_the_original(agent):
    client, model, stub = agent
    stored = stub.save(100, {"title": "旧稿"})
    thread = await create_thread(client, draftId=100, draftVersion=1)
    model.enqueue(tool_call("save_task_draft", {"fields": {"title": "新稿"}, "create_new": True}))
    _, events = await run(client, thread, "另存为一份新草稿")
    assert events[-1]["outcome"]["type"] == "success", events
    assert stub.drafts[100] == stored
    assert stub.drafts[101]["title"] == "新稿"
    assert (await thread_detail(client, thread))["activeDraftId"] == 101


@pytest.mark.parametrize("args", [{}, {"draft_id": 101}])
async def test_card_selects_a_different_draft_for_save(agent, args):
    client, model, stub = agent
    for i in (100, 101):
        stub.save(i, task_fields())
    thread = await create_thread(client, draftId=100)
    model.enqueue(tool_call("save_task_draft", {**args, "fields": {"location": "西门"}}))
    await run(client, thread, forwardedProps=action(draftId=101, draftVersion=1))
    assert stub.drafts[101]["location"] == "西门"
    assert stub.drafts[100]["draftVersion"] == 1
    assert (await thread_detail(client, thread))["activeDraftId"] == 101


@pytest.mark.parametrize("name", ["save_task_draft", "publish_task", "delete_task_draft"])
async def test_reference_does_not_lock_the_model_to_a_draft(agent, name):
    client, model, stub = agent
    for i in (100, 101):
        stub.save(i, task_fields())
    thread = await create_thread(client)
    args = {"draft_id": 100}
    if name == "save_task_draft":
        args["fields"] = {"location": "西门"}
        model.enqueue(tool_call("get_task_draft", {"draft_id": 100}, "read"))
    model.enqueue(tool_call(name, args))
    _, events = await run(
        client,
        thread,
        "参考这一份，处理另一份 100",
        forwardedProps={"references": {"draftId": 101, "draftVersion": 1}},
    )
    if name == "save_task_draft":
        assert events[-1]["outcome"]["type"] == "success", events
        assert stub.drafts[100]["location"] == "西门"
    else:
        assert (await thread_detail(client, thread))["pendingApproval"]["summary"]["draftId"] == 100
        assert all(method == "GET" for method, *_ in stub.calls)
    assert stub.drafts[101]["draftVersion"] == 1


async def test_card_bound_publish_uses_selected_id_when_model_omits_it(agent):
    client, model, stub = agent
    for i in (100, 101):
        stub.save(i, task_fields())
    thread = await create_thread(client, draftId=100)
    model.enqueue(tool_call("publish_task", {}))
    _, events = await run(client, thread, forwardedProps=action(draftId=101, draftVersion=1))
    assert (await thread_detail(client, thread))["pendingApproval"]["summary"]["draftId"] == 101
    await run(client, thread, resume=approval(events))
    assert list(stub.drafts) == [100]


async def test_task_action_without_proof_keeps_previous_viewed_proof(agent):
    client, model, stub = agent
    thread = await create_thread(client, taskId=69, proofId=4)
    stub.task.update(
        status="PENDING_CONFIRMATION",
        submissions=[{"proof": {"id": 5, "taskId": 69, "description": "新说明"}}],
    )
    model.enqueue(tool_call("handle_completion_proof", {"task_id": 69, "action": "confirm"}))
    _, events = await run(client, thread, forwardedProps=action(taskId=69))
    assert "凭证已更换" in str(events)
    assert (await thread_detail(client, thread))["pendingApproval"] is None


async def test_switching_draft_does_not_inherit_another_drafts_version(agent):
    client, model, stub = agent
    for i in (100, 101):
        stub.save(i, task_fields())
    thread = await create_thread(client, draftId=100)
    model.enqueue(tool_call("save_task_draft", {"fields": {"location": "西门"}}))
    _, events = await run(client, thread, forwardedProps=action(draftId=101))
    assert "RESOURCE_CONFLICT" in str(events)
    assert all(method == "GET" for method, *_ in stub.calls)
    assert (await thread_detail(client, thread))["activeDraftId"] == 101


@pytest.mark.parametrize("orphan", [{"proofId": 3}, {"draftVersion": 4}, {"termsVersion": 5}])
async def test_version_or_proof_requires_its_own_record_id(agent, orphan):
    client, _, _ = agent
    response = await client.post(f"{PREFIX}/threads", json=orphan, headers=auth_headers())
    assert response.status_code == 400
    thread = await create_thread(client)
    response, _ = await run(client, thread, forwardedProps=action(**orphan))
    assert response.status_code == 400


async def test_wrong_amount_type_cannot_create_a_draft(agent):
    client, model, stub = agent
    thread = await create_thread(client)
    model.enqueue(tool_call("save_task_draft", {"fields": {"rewardAmount": True}}))
    _, events = await run(client, thread, "保存报酬")
    assert events[-1]["type"] == "RUN_FINISHED"
    assert not stub.calls
    model.enqueue(tool_call("save_task_draft", {"fields": {"rewardAmount": 10}}, "corrected"))
    await run(client, thread, "报酬是 10 元")
    assert stub.drafts[100]["rewardAmount"] == 10


@pytest.mark.parametrize("name", ["save_task_draft", "publish_task"])
async def test_unknown_draft_argument_cannot_target_the_active_draft(agent, name):
    client, model, stub = agent
    stub.save(100, task_fields())
    thread = await create_thread(client, draftId=100)
    stub.calls.clear()
    args = {"draftId": 101}
    if name == "save_task_draft":
        args["fields"] = {"location": "西门"}
    model.enqueue(tool_call(name, args))
    _, events = await run(client, thread, "用草稿 101")
    assert events[-1]["outcome"]["type"] == "success"
    assert not stub.calls
    assert (await thread_detail(client, thread))["pendingApproval"] is None


@pytest.mark.parametrize("via_form", [True, False])
async def test_clarification_resumes_with_the_selected_draft(agent, via_form):
    client, model, stub = agent
    for i in (100, 101):
        stub.save(i, task_fields())
    thread = await create_thread(client, draftId=100)
    model.enqueue(clarify(), tool_call("save_task_draft", {"fields": {"location": "北门"}}))
    _, events = await run(client, thread, forwardedProps=action(draftId=101, draftVersion=1))
    interrupt = events[-1]["outcome"]["interrupts"][0]
    assert (await thread_detail(client, thread))["activeDraftId"] == 101
    if via_form:
        await run(
            client,
            thread,
            resume=[
                {
                    "interruptId": interrupt["id"],
                    "status": "resolved",
                    "payload": {"value": "北门"},
                }
            ],
        )
    else:
        await run(client, thread, resume=answer(events, "北门"))
    assert stub.drafts[100]["draftVersion"] == 1
    assert stub.drafts[101]["location"] == "北门"


@pytest.mark.parametrize("source", ["thread", "card", "unversioned"])
async def test_clarification_keeps_the_original_draft_version_after_refresh(agent, source):
    client, model, stub = agent
    stub.save(100, {**task_fields(), "location": "东门"})
    initial = {} if source == "unversioned" else {"draftId": 100}
    thread = await create_thread(client, **initial)
    updated = stub.save(100, {**task_fields(), "location": "西门"})
    save = tool_call("save_task_draft", {"fields": {"location": "南门", "rewardAmount": 15}})
    model.enqueue(tool_call("get_task_draft", {"draft_id": 100}, "read"), clarify(), save)
    if source != "thread":
        _, first = await run(client, thread, forwardedProps=action(draftId=100))
    else:
        _, first = await run(client, thread, "把东门改成南门，再调一下报酬")
    assert "RESOURCE_CONFLICT" in str(first)
    assert first[-1]["outcome"]["type"] == "interrupt"
    _, events = await run(client, thread, resume=answer(first, "15 元"))
    assert any(
        "RESOURCE_CONFLICT" in e["content"] for e in events if e["type"] == "TOOL_CALL_RESULT"
    )
    assert stub.drafts[100] == updated
    assert all(method == "GET" for method, *_ in stub.calls)

    model.enqueue(save)
    await run(client, thread, "看过最新草稿了，继续改为南门和 15 元")
    assert stub.drafts[100]["location"] == "南门"
    assert stub.drafts[100]["draftVersion"] == 3


@pytest.mark.parametrize("source", ["thread", "card", "lookup"])
async def test_changed_proof_is_not_substituted_after_clarification(agent, source):
    client, model, stub = agent
    original = {"taskId": 69, "proofId": 4}
    thread = await create_thread(client, **(original if source == "thread" else {}))
    proof = {"id": 4 if source == "lookup" else 5, "taskId": 69, "description": "完成说明"}
    stub.task.update(status="PENDING_CONFIRMATION", submissions=[{"proof": proof}])
    model.enqueue(
        tool_call("get_fulfillment_detail", {"task_id": 69}, "read"),
        clarify(),
        tool_call("handle_completion_proof", {"task_id": 69, "action": "confirm"}),
    )
    if source == "card":
        _, first = await run(client, thread, forwardedProps=action(**original))
    else:
        _, first = await run(client, thread, "验收刚才看到的凭证")
    assert first[-1]["outcome"]["type"] == "interrupt"
    proof["id"] = 5
    _, events = await run(client, thread, resume=answer(first, "确认"))
    assert "凭证已更换" in str(events)
    assert (await thread_detail(client, thread))["pendingApproval"] is None


@pytest.mark.parametrize("tool", ["cancel_task", "copy_task_to_draft"])
async def test_task_reference_allows_other_task_in_same_request(agent, tool):
    client, model, stub = agent
    thread = await create_thread(client)
    stub.routes["GET", "/tasks/70"] = {
        **stub.task,
        "id": 70,
        "status": "COMPLETED" if tool == "copy_task_to_draft" else "OPEN",
    }
    model.enqueue(tool_call(tool, {"task_id": 70}))
    _, events = await run(client, thread, forwardedProps=action(taskId=69))
    assert stub.calls[0][:2] == ("GET", "/tasks/70")
    if tool == "cancel_task":
        assert events[-1]["outcome"]["interrupts"][0]["metadata"]["summary"]["taskId"] == 70
        assert all(method == "GET" for method, *_ in stub.calls)
    else:
        assert len(stub.drafts) == 1
        assert events[-1]["outcome"]["type"] == "success"
