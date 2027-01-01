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


def reply(question, value):
    return {"userAction": {"name": "answer", "questionId": question["questionId"], "answer": value}}


@pytest.mark.parametrize("invalid", [[QUESTIONS[0], QUESTIONS[0]], [{"id": "site", "prompt": ""}]])
async def test_invalid_question_returns_a_tool_error_and_allows_correction(agent, invalid):
    client, model, _ = agent
    thread = await create_thread(client)
    model.enqueue(
        question_call("bad", questions=invalid),
        question_call("corrected", mode="async", questions=QUESTIONS),
    )
    _, events = await run(client, thread, "补充校区和时间")
    assert finished(events)
    (card,) = cards(events)
    assert card["questions"][0]["id"] == "site"
    error = next(
        m for m in model.calls[-1] if isinstance(m, ToolMessage) and m.tool_call_id == "bad"
    )
    assert error.status == "error" and error.text
    assert [
        (e["toolCallId"], e["metadata"]["status"])
        for e in events
        if e["type"] == "TOOL_CALL_RESULT"
    ] == [("bad", "error"), ("corrected", "success")]
    assert not (await thread_detail(client, thread))["pendingInterrupts"]


async def test_sync_question_keeps_its_card_and_answer_after_restart(settings):
    model = ScriptedModel()
    model.enqueue(question_call(questions=QUESTIONS))
    app = app_with_model(settings, model, BusinessStub())
    async with app.router.lifespan_context(app), http_client(app) as client:
        thread = await create_thread(client)
        _, events = await run(client, thread, "一起确定地点和时间")
        assert not cards(events)
        card = events[-1]["outcome"]["interrupts"][0]["metadata"]
        assert card["mode"] == "sync"
        assert "a2ui_operations" not in str(events)
    app = app_with_model(settings, model, BusinessStub())
    async with app.router.lifespan_context(app), http_client(app) as client:
        detail = await thread_detail(client, thread)
        key = card["questionId"]
        assert history(detail)[key]["status"] == "pending"
        assert detail["pendingInterrupts"][0]["question"] == card
        assert (await run(client, thread, "另外的事"))[0].status_code == 409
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


async def test_async_cards_accept_out_of_order_replies_after_restart(settings):
    model = ScriptedModel()
    model.enqueue(
        question_call("one", mode="async", questions=QUESTIONS),
        question_call("two", mode="async"),
        AIMessage(content="候选列表已整理"),
    )
    app = app_with_model(settings, model, BusinessStub())
    async with app.router.lifespan_context(app), http_client(app) as client:
        thread = await create_thread(client)
        _, events = await run(client, thread, "先帮我找几个候选")
        assert finished(events), events
        first, second = cards(events)
        assert first["mode"] == second["mode"] == "async"
        assert first["questionId"] != second["questionId"]
        assert (await thread_detail(client, thread))["pendingInterrupts"] == []
        assert events.index(
            next(e for e in events if e.get("activityType") == "question")
        ) < events.index(next(e for e in events if e["type"] == "TEXT_MESSAGE_CONTENT"))
    app = app_with_model(settings, model, BusinessStub())
    async with app.router.lifespan_context(app), http_client(app) as client:
        other = await create_thread(client)
        assert (await run(client, other, forwardedProps=reply(first, VALID)))[0].status_code == 409
        await run(client, thread, "先说说报酬")
        assert [c["status"] for c in history(await thread_detail(client, thread)).values()] == [
            "pending",
            "pending",
        ]
        _, done = await run(client, thread, forwardedProps=reply(second, "暂时待定"))
        assert finished(done)
        assert second["questionId"] in model.calls[-1][-1].text
        assert (await run(client, thread, forwardedProps=reply(second, "重复")))[
            0
        ].status_code == 409
        assert (await run(client, thread, forwardedProps=reply(first, {"site": "未知"})))[
            0
        ].status_code == 400
        await run(client, thread, forwardedProps=reply(first, VALID))
        detail = await thread_detail(client, thread)
        assert [c["status"] for c in history(detail).values()] == ["answered", "answered"]
        replies = [m for m in detail["timeline"] if m.get("questionId")]
        assert [m["questionId"] for m in replies] == [second["questionId"], first["questionId"]]
        assert replies[0]["content"] == "暂时待定" and replies[1]["payload"] == VALID


@pytest.mark.parametrize("mode", ["sync", "async"])
async def test_card_answer_only_references_the_question(agent, mode):
    client, model, _ = agent
    thread = await create_thread(client)
    model.enqueue(question_call(mode=mode))
    _, events = await run(client, thread, "选地点")
    if mode == "sync":
        card = events[-1]["outcome"]["interrupts"][0]["metadata"]
    else:
        (card,) = cards(events)
    resume = answer(events, "北门") if mode == "sync" else None
    props = reply(card, "北门") if mode == "async" else {}
    invalid = {**props, "references": [{"type": "task", "taskId": 69}]}
    response, _ = await run(client, thread, resume=resume, forwardedProps=invalid)
    assert response.status_code == 400
    assert history(await thread_detail(client, thread))[card["questionId"]]["status"] == "pending"
    _, done = await run(client, thread, resume=resume, forwardedProps=props)
    assert finished(done)
    assert all(
        "references" not in item for item in (await thread_detail(client, thread))["timeline"]
    )
