from langchain_core.messages import AIMessage, ToolMessage
from scripted import (
    PREFIX,
    answer,
    create_thread,
    finished,
    question_call,
    run,
    thread_detail,
    tool_call,
)
from support import auth_headers, business_id

from campusbridge_agent.harness.state import graph_config


async def page(client, thread, size, before=None):
    params = {"limit": size}
    if before:
        params["before"] = before
    response = await client.get(f"{PREFIX}/threads/{thread}", params=params, headers=auth_headers())
    assert response.is_success
    data = response.json()["data"]
    if data["hasMore"]:
        assert data["nextBefore"] == data["timeline"][0]["itemId"]
    else:
        assert data["nextBefore"] is None
    return data["timeline"], data["nextBefore"]


async def test_parallel_file_receipts_follow_checkpoint_order_across_pages(agent):
    client, model, _ = agent
    thread = await create_thread(client)
    await run(client, thread, "先记一下今天的安排")
    calls = [
        tool_call("ls", {"path": "/skills/"}, "z"),
        tool_call("grep", {"pattern": "发布", "path": "/skills/"}, "d"),
        tool_call("read_file", {"file_path": "/skills/task-publishing/SKILL.md"}, "b"),
        tool_call("glob", {"pattern": "/skills/*/SKILL.md"}, "a"),
    ]
    model.enqueue(AIMessage(content="我查一下资料", tool_calls=[c.tool_calls[0] for c in calls]))
    _, events = await run(client, thread, "看看发布的规则")
    graph = client._transport.app.state.services.graph
    snapshot = await graph.aget_state(graph_config(thread))
    results = [m for m in snapshot.values["messages"] if isinstance(m, ToolMessage)]
    whole = (await thread_detail(client, thread))["timeline"]
    assert [i.get("role", i["kind"]) for i in whole] == [
        "user",
        "assistant",
        "user",
        "assistant",
        *(4 * ["tool_call"]),
        *(4 * ["tool_result"]),
        "assistant",
    ]
    start = events[0]["metadata"]["turnStartedAt"]
    assert start == whole[2]["createdAt"]
    assert all(i["turnStartedAt"] == start for i in whole[2:])
    assert whole[0]["turnStartedAt"] != start
    final = events[-1]["metadata"]
    assert whole[-1]["itemId"] == "message:" + final["finalAnswerId"]
    assert whole[-1]["durationMs"] == final["durationMs"] >= 0
    assert "durationMs" not in whole[3]
    assert [e["messageId"] for e in events if e["type"] == "TEXT_MESSAGE_START"].count(
        final["finalAnswerId"]
    ) == 1
    assert [i["toolCallId"] for i in whole[4:8]] == ["z", "d", "b", "a"]
    assert [i["toolCallId"] for i in whole[8:12]] == [m.tool_call_id for m in results]
    assert all("createdAt" not in i for i in whole[8:12])
    tail, before = await page(client, thread, 3)
    await run(client, thread, "新的消息")
    while before:
        older, before = await page(client, thread, 3, before)
        tail = older + tail
    assert tail == whole


async def test_question_stays_at_its_call_across_partial_resume_and_pagination(agent):
    client, model, _ = agent
    thread = await create_thread(client)
    calls = [
        question_call("site"),
        tool_call("cancel_task", {"taskId": business_id(69)}, "cancel"),
        tool_call("get_task_detail", {"taskId": business_id(69)}, "detail"),
    ]
    model.enqueue(AIMessage(content="", tool_calls=[c.tool_calls[0] for c in calls]))
    _, events = await run(client, thread, "先核对任务")
    waiting = await thread_detail(client, thread)
    assert waiting["turnStartedAt"] == events[0]["metadata"]["turnStartedAt"]
    pending = waiting["timeline"]
    assert [i["kind"] for i in pending] == [
        "message",
        "tool_call",
        "question",
        "tool_call",
        "tool_call",
        "tool_result",
    ]
    assert pending[2]["status"] == "pending"
    _, partial = await run(client, thread, resume=answer(events, {"type": "reject"}, 1))
    _, done = await run(client, thread, resume=answer(partial, "北门"))
    assert finished(done)
    start = events[0]["metadata"]["turnStartedAt"]
    assert partial[0]["metadata"]["turnStartedAt"] == done[0]["metadata"]["turnStartedAt"] == start
    assert "durationMs" not in (partial[-1].get("metadata") or {})
    assert done[-1]["metadata"]["durationMs"] > 0
    history = (await thread_detail(client, thread))["timeline"]
    assert history[2]["itemId"] == pending[2]["itemId"]
    assert history[2]["status"] == "answered"
    assert history[2]["replyId"] == next(i["itemId"] for i in history if i.get("content") == "北门")
    assert [i["kind"] for i in history if i.get("toolCallId") == "cancel"] == [
        "tool_call",
        "decision",
    ]
    assert [
        event["toolCallId"]
        for event in events + partial + done
        if event["type"] == "TOOL_CALL_RESULT"
    ] == ["detail", "site"]
    assert [
        i["content"]
        for i in history
        if i.get("toolCallId") == "site" and i["kind"] == "tool_result"
    ] == ["{}"]
    assert sum(i.get("content") == "北门" for i in history) == 1
    before = None
    for item in reversed(history):
        items, before = await page(client, thread, 1, before)
        assert items == [item]
    assert not before
