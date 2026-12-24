import json

import pytest
from langchain_core.messages import AIMessage
from scripted import (
    PREFIX,
    approval,
    create_thread,
    run,
    task_fields,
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


async def detail(client, thread):
    response = await client.get(f"{PREFIX}/threads/{thread}", headers=auth_headers())
    assert response.status_code == 200
    return response.json()["data"]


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
    assert (await detail(client, thread))["activeDraftId"] == 100
    model.enqueue(tool_call("get_task_draft", {"draft_id": 102}))
    _, events = await run(client, thread, "选第二份")
    assert events[-1]["type"] == "RUN_FINISHED"
    assert (await detail(client, thread))["activeDraftId"] == 102


@pytest.mark.parametrize("other", ["save_task_draft", "get_task_draft", "copy_task_to_draft"])
async def test_parallel_draft_changes_block_writes_before_dispatch(agent, other):
    client, model, stub = agent
    stub.save(101, task_fields())
    thread = await create_thread(client)
    save = {"fields": {"title": "保存一次"}}
    args = {
        "save_task_draft": save,
        "get_task_draft": {"draft_id": 101},
        "copy_task_to_draft": {"task_id": 69},
    }
    model.enqueue(
        AIMessage(
            content="",
            tool_calls=[
                {"name": "save_task_draft", "args": save, "id": "first"},
                {"name": other, "args": args[other], "id": "other"},
            ],
        )
    )
    _, events = await run(client, thread, "保存草稿")
    assert events[-1]["type"] == "RUN_FINISHED"
    assert all(method == "GET" for method, *_ in stub.calls)
    assert (await detail(client, thread))["activeDraftId"] is None
    model.enqueue(tool_call("save_task_draft", save))
    _, events = await run(client, thread, "只保存一次")
    assert events[-1]["type"] == "RUN_FINISHED"
    assert sum(method == "POST" for method, *_ in stub.calls) == 1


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
    assert (await detail(client, thread))["activeDraftId"] == 101


@pytest.mark.parametrize("name", ["save_task_draft", "publish_task", "delete_task_draft"])
async def test_draft_tool_cannot_override_explicit_card_selection(agent, name):
    client, model, stub = agent
    for i in (100, 101):
        stub.save(i, task_fields())
    thread = await create_thread(client, draftId=100)
    args = {"draft_id": 100}
    if name == "save_task_draft":
        args["fields"] = {"location": "西门"}
    model.enqueue(tool_call(name, args))
    _, events = await run(client, thread, forwardedProps=action(draftId=101, draftVersion=1))
    assert "VALIDATION_FAILED" in str(events)
    assert (await detail(client, thread))["pendingApproval"] is None
    assert all(method == "GET" for method, *_ in stub.calls)


async def test_card_bound_publish_uses_selected_id_when_model_omits_it(agent):
    client, model, stub = agent
    for i in (100, 101):
        stub.save(i, task_fields())
    thread = await create_thread(client, draftId=100)
    model.enqueue(tool_call("publish_task", {}))
    _, events = await run(client, thread, forwardedProps=action(draftId=101, draftVersion=1))
    assert (await detail(client, thread))["pendingApproval"]["summary"]["draftId"] == 101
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
    assert (await detail(client, thread))["pendingApproval"] is None


async def test_switching_draft_does_not_inherit_another_drafts_version(agent):
    client, model, stub = agent
    for i in (100, 101):
        stub.save(i, task_fields())
    thread = await create_thread(client, draftId=100)
    model.enqueue(tool_call("save_task_draft", {"fields": {"location": "西门"}}))
    _, events = await run(client, thread, forwardedProps=action(draftId=101))
    assert "RESOURCE_CONFLICT" in str(events)
    assert all(method == "GET" for method, *_ in stub.calls)
    assert (await detail(client, thread))["activeDraftId"] == 101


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
    assert (await detail(client, thread))["pendingApproval"] is None


def clarify():
    return tool_call(
        "ask_user",
        {
            "surface_id": "clarify",
            "prompt": "请补充说明",
            "components": [{"id": "root", "component": "Text", "text": "请补充说明"}],
            "data_model": {},
        },
        "clarify",
    )


@pytest.mark.parametrize("via_form", [True, False])
async def test_clarification_resumes_with_the_selected_draft(agent, via_form):
    client, model, stub = agent
    for i in (100, 101):
        stub.save(i, task_fields())
    thread = await create_thread(client, draftId=100)
    model.enqueue(clarify(), tool_call("save_task_draft", {"fields": {"location": "北门"}}))
    _, events = await run(client, thread, forwardedProps=action(draftId=101, draftVersion=1))
    interrupt = events[-1]["outcome"]["interrupts"][0]
    assert (await detail(client, thread))["activeDraftId"] == 101
    if via_form:
        await run(
            client,
            thread,
            resume=[
                {
                    "interruptId": interrupt["id"],
                    "status": "resolved",
                    "payload": {"location": "北门"},
                }
            ],
        )
    else:
        await run(client, thread, "北门")
    assert stub.drafts[100]["draftVersion"] == 1
    assert stub.drafts[101]["location"] == "北门"


async def test_changed_proof_is_not_substituted_after_clarification(agent):
    client, model, stub = agent
    thread = await create_thread(client)
    stub.task.update(
        status="PENDING_CONFIRMATION",
        submissions=[{"proof": {"id": 5, "taskId": 69, "description": "新说明"}}],
    )
    model.enqueue(
        clarify(), tool_call("handle_completion_proof", {"task_id": 69, "action": "confirm"})
    )
    await run(client, thread, forwardedProps=action(taskId=69, proofId=4))
    _, events = await run(client, thread, "确认")
    assert "凭证已更换" in str(events)
    assert (await detail(client, thread))["pendingApproval"] is None


@pytest.mark.parametrize("tool", ["cancel_task", "copy_task_to_draft"])
async def test_card_cannot_be_redirected_to_another_task(agent, tool):
    client, model, stub = agent
    thread = await create_thread(client)
    stub.routes["GET", "/tasks/70"] = {
        **stub.task,
        "id": 70,
        "status": "COMPLETED" if tool == "copy_task_to_draft" else "OPEN",
    }
    model.enqueue(tool_call(tool, {"task_id": 70}))
    _, events = await run(client, thread, forwardedProps=action(taskId=69))
    assert "VALIDATION_FAILED" in str(events)
    assert (await detail(client, thread))["pendingApproval"] is None
    assert not stub.calls
