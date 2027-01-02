import json

import pytest
from langchain_core.messages import AIMessage, ToolMessage
from scripted import (
    BusinessStub,
    ScriptedModel,
    answer,
    app_with_model,
    create_thread,
    finished,
    http_client,
    question_call,
    run,
    thread_detail,
)
from support import business_id

QUESTIONS = [
    {"id": "site", "prompt": "哪个校区？", "options": ["仙林", "鼓楼"], "allowFreeText": False},
    {"id": "slots", "prompt": "什么时间方便？", "options": ["上午", "下午"], "multiple": True},
    {"id": "address", "prompt": "具体地址？"},
]
VALID = {"site": "仙林", "slots": ["上午", "下午"], "address": "北门"}


def cards(events):
    return [item["content"] for item in events if item.get("activityType") == "question"]


def history(detail):
    return {
        item["question"]["questionId"]: item
        for item in detail["timeline"]
        if item["kind"] == "question"
    }


@pytest.mark.parametrize("invalid", [[QUESTIONS[0], QUESTIONS[0]], [{"id": "site", "prompt": ""}]])
async def test_invalid_question_returns_a_tool_error_and_allows_correction(agent, invalid):
    client, model, _ = agent
    thread = await create_thread(client)
    model.enqueue(
        question_call("bad", questions=invalid),
        question_call("corrected", questions=QUESTIONS),
    )
    _, events = await run(client, thread, "补充校区和时间")
    (pending,) = events[-1]["outcome"]["interrupts"]
    card = pending["metadata"]
    assert card["questions"][0]["id"] == "site"
    error = next(
        m for m in model.calls[-1] if isinstance(m, ToolMessage) and m.tool_call_id == "bad"
    )
    assert error.status == "error" and error.text
    assert [
        (e["toolCallId"], e["metadata"]["status"])
        for e in events
        if e["type"] == "TOOL_CALL_RESULT"
    ] == [("bad", "error")]
    assert (await thread_detail(client, thread))["pendingInterrupts"][0]["question"] == card


async def test_sync_question_keeps_its_card_and_answer_after_restart(settings):
    model = ScriptedModel()
    model.enqueue(question_call(questions=QUESTIONS))
    app = app_with_model(settings, model, BusinessStub())
    async with app.router.lifespan_context(app), http_client(app) as client:
        thread = await create_thread(client)
        _, events = await run(client, thread, "一起确定地点和时间")
        assert not cards(events)
        card = events[-1]["outcome"]["interrupts"][0]["metadata"]
        assert "mode" not in card
        assert "a2ui_operations" not in str(events)
    app = app_with_model(settings, model, BusinessStub())
    async with app.router.lifespan_context(app), http_client(app) as client:
        detail = await thread_detail(client, thread)
        key = card["questionId"]
        assert history(detail)[key]["status"] == "pending"
        assert detail["pendingInterrupts"][0]["question"] == card
        for bad in (
            {"site": "未知"},
            {"slots": "下午"},
            {"slots": ["上午", "上午"]},
            {"x": "n"},
            None,
            {},
        ):
            assert (await run(client, thread, resume=answer(events, bad)))[0].status_code == 400
        _, done = await run(client, thread, resume=answer(events, VALID))
        assert finished(done), done
        assert any(isinstance(m, ToolMessage) and "北门" in m.text for m in model.calls[-1])
        detail = await thread_detail(client, thread)
        assert not detail["pendingInterrupts"]
        row = history(detail)[key]
        assert row["status"] == "answered" and row["question"] == card
        (message,) = [item for item in detail["timeline"] if item["kind"] == "form_reply"]
        assert message["payload"] == VALID and message["questionId"] == key
        assert row["replyId"] == message["itemId"]


@pytest.mark.parametrize("together", [False, True])
async def test_parallel_sync_questions_accept_only_targeted_replies(agent, together):
    client, model, _ = agent
    thread = await create_thread(client)
    model.enqueue(
        AIMessage(content="", tool_calls=[question_call(key).tool_calls[0] for key in ("a", "b")])
    )
    _, events = await run(client, thread, "两件事分别问")
    assert not cards(events)
    questions = [i["metadata"] for i in events[-1]["outcome"]["interrupts"]]
    assert len(questions) == 2 and questions[0]["questionId"] != questions[1]["questionId"]
    first = answer(events, "明天")[0]
    second = {"interruptId": events[-1]["outcome"]["interrupts"][1]["id"], "status": "cancelled"}
    for bad in ([first, first], [first, {**second, "interruptId": "no"}]):
        assert (await run(client, thread, resume=bad))[0].status_code == 400
    if together:
        _, done = await run(client, thread, resume=[second, first])
    else:
        _, partial = await run(client, thread, resume=[second])
        assert [i["id"] for i in partial[-1]["outcome"]["interrupts"]] == [first["interruptId"]]
        _, done = await run(client, thread, resume=[first])
    assert finished(done)
    results = {
        m.tool_call_id: json.loads(m.text) for m in model.calls[-1] if isinstance(m, ToolMessage)
    }
    assert results == {"a": "明天", "b": {"skipped": True}}
    detail = await thread_detail(client, thread)
    assert not any(item["kind"] == "form_reply" for item in detail["timeline"])
    assert sorted(c["status"] for c in history(detail).values()) == ["answered", "cancelled"]
    assert len([m for m in detail["timeline"] if m.get("content") == "明天"]) == 1


@pytest.mark.parametrize("count", [1, 2])
async def test_message_skips_pending_questions_and_continues_same_turn(agent, count):
    client, model, _ = agent
    thread = await create_thread(client)
    calls = [question_call(str(i)).tool_calls[0] for i in range(count)]
    model.enqueue(AIMessage(content="", tool_calls=calls))
    _, asked = await run(client, thread, "找任务")
    start = (await thread_detail(client, thread))["turnStartedAt"]
    assert len(asked[-1]["outcome"]["interrupts"]) == count
    assert (await run(client, thread, "   "))[0].status_code == 400
    assert len((await thread_detail(client, thread))["pendingInterrupts"]) == count

    text = f"改成看看[图书馆](cb://post/{business_id(4)})的帖子"
    _, done = await run(client, thread, text)
    assert finished(done), done
    messages = model.calls[-1]
    results = [json.loads(m.text) for m in messages if isinstance(m, ToolMessage)]
    assert results == [{"skipped": True}] * count
    assert messages[-1].text.endswith(text)
    assert sum(m.text.endswith(text) for m in messages) == 1
    detail = await thread_detail(client, thread)
    assert detail["title"] == "找任务" and not detail["pendingInterrupts"]
    assert [item["status"] for item in history(detail).values()] == ["cancelled"] * count
    (row,) = [item for item in detail["timeline"] if item.get("content") == text]
    assert row["turnStartedAt"] == start and row["role"] == "user"
    assert not any(item["kind"] == "form_reply" for item in detail["timeline"])


async def test_card_answer_only_references_the_question(agent):
    client, model, _ = agent
    thread = await create_thread(client)
    model.enqueue(question_call())
    _, events = await run(client, thread, "选地点")
    card = events[-1]["outcome"]["interrupts"][0]["metadata"]
    resume = answer(events, "北门")
    invalid = {"references": [{"type": "task", "taskId": business_id(69)}]}
    response, _ = await run(client, thread, resume=resume, forwardedProps=invalid)
    assert response.status_code == 400
    assert history(await thread_detail(client, thread))[card["questionId"]]["status"] == "pending"
    _, done = await run(client, thread, resume=resume)
    assert finished(done)
    assert all(
        "references" not in item for item in (await thread_detail(client, thread))["timeline"]
    )
