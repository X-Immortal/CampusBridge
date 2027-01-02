import json

import pytest
from langchain_core.messages import AIMessage, ToolMessage
from scripted import (
    answer,
    create_thread,
    finished,
    question_call,
    run,
    task_fields,
    thread_detail,
    tool_call,
)
from support import business_id


async def test_read_two_drafts_and_edit_the_first_twice(agent):
    client, model, stub = agent
    thread = await create_thread(client)
    original = {
        **task_fields(),
        "description": "请按清单核对物品。" * 150,
        "routeHint": "柜号 12，口令 72",
    }
    stub.save(business_id(7), original)
    other = stub.save(business_id(8), {"title": "另一份草稿"})
    model.enqueue(
        tool_call("get_task_draft", {"draftId": business_id(7)}, "a"),
        tool_call("get_task_draft", {"draftId": business_id(8)}, "b"),
        tool_call(
            "update_task_draft",
            {"draftId": business_id(7), "draftVersion": 1, **original, "rewardAmount": 15},
            "raise",
        ),
        tool_call(
            "update_task_draft",
            {
                "draftId": business_id(7),
                "draftVersion": 2,
                **original,
                "rewardAmount": 15,
                "location": "北门",
            },
            "move",
        ),
    )
    _, events = await run(
        client,
        thread,
        "比较两份，给甲加五块，地点再改成北门",
        forwardedProps={
            "references": [
                {"type": "draft", "draftId": business_id(7), "draftVersion": 1},
                {"type": "draft", "draftId": business_id(8), "draftVersion": 1},
            ]
        },
    )
    assert finished(events), events
    assert [(m, path) for m, path, *_ in stub.calls] == [
        ("GET", f"/task-drafts/{business_id(7)}"),
        ("GET", f"/task-drafts/{business_id(8)}"),
        ("PUT", f"/task-drafts/{business_id(7)}"),
        ("PUT", f"/task-drafts/{business_id(7)}"),
    ]
    results = {
        m.tool_call_id: json.loads(m.text) for m in model.calls[-1] if isinstance(m, ToolMessage)
    }
    assert results["a"]["description"] == original["description"]
    assert results["a"]["routeHint"] == original["routeHint"]
    assert [results[key]["draftVersion"] for key in ("a", "raise", "move")] == [1, 2, 3]
    assert (
        stub.drafts[business_id(7)]["rewardAmount"] == 15
        and stub.drafts[business_id(7)]["location"] == "北门"
    )
    assert stub.drafts[business_id(7)]["routeHint"] == original["routeHint"]
    assert stub.drafts[business_id(8)] == other


async def test_replace_only_sends_the_model_supplied_content(agent):
    client, model, stub = agent
    stub.save(business_id(7), {**task_fields(), "routeHint": "旧取件码"})
    thread = await create_thread(client)
    fields = {
        "title": "只留标题",
        "requiresProof": False,
        "rewardAmount": None,
        "deadline": None,
        "category": None,
    }
    model.enqueue(
        tool_call("update_task_draft", {"draftId": business_id(7), "draftVersion": 1, **fields})
    )
    _, events = await run(client, thread, "把原来的内容清掉")
    assert finished(events)
    assert [call[:3] for call in stub.calls] == [("PUT", f"/task-drafts/{business_id(7)}", fields)]
    (result,) = [json.loads(e["content"]) for e in events if e["type"] == "TOOL_CALL_RESULT"]
    assert result["title"] == fields["title"]
    assert result["category"] is result["deadline"] is result["rewardAmount"] is None


async def test_sdk_receives_local_time_and_returns_the_offset_to_the_model(agent):
    client, model, stub = agent
    thread = await create_thread(client)
    model.enqueue(tool_call("create_task_draft", {"deadline": "2027-01-01T16:30:00Z"}))
    _, events = await run(client, thread, "保存这个截止时间")
    assert stub.calls[0][2] == {"deadline": "2027-01-02T00:30:00"}
    (result,) = [json.loads(e["content"]) for e in events if e["type"] == "TOOL_CALL_RESULT"]
    assert result["deadline"] == "2027-01-02T00:30:00+08:00"


async def test_draft_conflict_is_returned_to_model_before_any_new_lookup(agent):
    client, model, stub = agent
    thread = await create_thread(client)
    stub.save(business_id(7), {"title": "取件", "rewardAmount": 10})
    stub.save(business_id(7), {"title": "取件", "rewardAmount": 10, "location": "北门"})
    model.enqueue(
        tool_call(
            "update_task_draft",
            {"draftId": business_id(7), "draftVersion": 1, "title": "取件", "rewardAmount": 15},
            "old",
        ),
        tool_call("get_task_draft", {"draftId": business_id(7)}, "read"),
        tool_call(
            "update_task_draft",
            {
                "draftId": business_id(7),
                "draftVersion": 2,
                "title": "取件",
                "rewardAmount": 15,
                "location": "北门",
            },
            "save",
        ),
    )
    _, done = await run(client, thread, "草稿报酬加五块")
    assert finished(done)
    assert "RESOURCE_CONFLICT" in model.calls[1][-2].text
    assert [c[0] for c in stub.calls] == ["PUT", "GET", "PUT"]
    assert (
        stub.drafts[business_id(7)]["location"] == "北门"
        and stub.drafts[business_id(7)]["rewardAmount"] == 15
    )


@pytest.mark.parametrize("parallel", [True, False])
async def test_identical_draft_saves_are_independent_calls(agent, parallel):
    client, model, stub = agent
    thread = await create_thread(client)
    args = {"title": "代取快递"}
    first, second = [tool_call("create_task_draft", args, key) for key in ("a", "b")]
    if parallel:
        model.enqueue(AIMessage(content="", tool_calls=first.tool_calls + second.tool_calls))
    else:
        model.enqueue(first, question_call(), second)
    _, events = await run(client, thread, "先存两份一样的草稿")
    if not parallel:
        _, events = await run(client, thread, resume=answer(events, "再存一份相同的"))
    assert finished(events), events
    assert [c[0] for c in stub.calls] == ["POST", "POST"]
    history = (await thread_detail(client, thread))["timeline"]
    results = {
        i["toolCallId"]: json.loads(i["content"])["id"]
        for i in history
        if i["kind"] == "tool_result"
    }
    assert results.keys() == {"a", "b"}
    assert set(results.values()) == {business_id(100), business_id(101)}


async def test_question_reply_can_refer_to_another_draft(agent):
    client, model, stub = agent
    thread = await create_thread(client)
    stub.save(business_id(7), {"title": "旧稿"})
    stub.save(business_id(8), {"title": "新稿"})
    model.enqueue(
        question_call(),
        tool_call(
            "update_task_draft",
            {"draftId": business_id(8), "draftVersion": 1, "title": "新稿", "campus": "鼓楼"},
            "edit",
        ),
    )
    _, asked = await run(
        client,
        thread,
        "改一下校区",
        forwardedProps={
            "references": [{"type": "draft", "draftId": business_id(7), "draftVersion": 1}]
        },
    )
    _, events = await run(client, thread, resume=answer(asked, "改的是 8 号草稿，鼓楼"))
    assert finished(events), events
    assert [c[:2] for c in stub.calls] == [("PUT", f"/task-drafts/{business_id(8)}")]
    assert stub.drafts[business_id(8)]["campus"] == "鼓楼"
    assert any("改一下校区" in m.text and business_id(7) in m.text for m in model.calls[-1])


@pytest.mark.parametrize(
    "args",
    [
        {"draftId": business_id(7)},
        {"draftVersion": 1},
        {"draftId": business_id(7), "draftVersion": "1"},
    ],
)
async def test_incomplete_draft_target_is_a_parameter_error(agent, args):
    client, model, stub = agent
    thread = await create_thread(client)
    model.enqueue(tool_call("update_task_draft", {**args, "title": "取件"}))
    _, events = await run(
        client,
        thread,
        "更新草稿",
        forwardedProps={
            "references": [{"type": "draft", "draftId": business_id(7), "draftVersion": 1}]
        },
    )
    assert finished(events), events
    assert not stub.calls
    (result,) = [m for m in model.calls[-1] if isinstance(m, ToolMessage)]
    assert result.status == "error"
