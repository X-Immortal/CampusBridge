from unittest.mock import AsyncMock

from langchain_core.messages import AIMessage, HumanMessage, ToolMessage
from scripted import PREFIX, create_thread, run, tool_call
from support import auth_headers


async def fill_history(app, thread):
    config = {"configurable": {"thread_id": thread}}
    early = [
        message
        for i in range(35)
        for message in (
            HumanMessage(content=f"history-{i} " + "a" * 3700),
            AIMessage(content=f"reply-{i}"),
        )
    ]
    early[0].response_metadata.update(
        createdAt="2026-04-27T10:00:00+08:00",
        references=[{"type": "draft", "draftId": 42, "draftVersion": 3}],
    )
    await app.state.services.graph.aupdate_state(config, {"messages": early}, as_node="__start__")
    return early


async def test_rolling_summary_preserves_history_and_reuses_recall(agent):
    client, model, _ = agent
    services = client._transport.app.state.services
    services.memories.recall = AsyncMock(return_value={"memories": ["图书馆"]})
    thread = await create_thread(client)
    config = {"configurable": {"thread_id": thread}}
    early = await fill_history(client._transport.app, thread)
    model.enqueue(
        AIMessage(content="历史摘要：用户此前讨论过东校区取件草稿"),
        tool_call("list_notifications", {"unreadOnly": True}, "notices"),
        tool_call("list_my_task_drafts", {}, "drafts"),
    )
    _, events = await run(client, thread, "帮我看看")
    assert events[-1]["outcome"]["type"] == "success", events[-1]
    assert "东校区取件草稿" not in str(events)
    assert "history-0 " not in str(events)
    summary_input = next(m.text for call in model.calls for m in call if "history-0 " in m.text)
    assert "2026-04-27T10:00:00+08:00" in summary_input and "draftVersion" in summary_input
    turns = [call for call in model.calls if any(m.text.endswith("帮我看看") for m in call)]
    assert {m.tool_call_id for m in turns[-1] if isinstance(m, ToolMessage)} == {
        "notices",
        "drafts",
    }
    for call in turns:
        assert all("history-0 " not in m.text for m in call)
        assert any("图书馆" in m.text for m in call)
        assert any("东校区取件草稿" in m.text for m in call)

    saved = (await services.graph.aget_state(config)).values["messages"]
    assert [m.content for m in saved[: len(early)]] == [m.content for m in early]
    assert services.memories.recall.await_count == 1
    cold = (
        await client.get(
            f"{PREFIX}/threads/{thread}",
            params={"limit": 100},
            headers=auth_headers(),
        )
    ).json()["data"]["timeline"]
    original = next(item for item in cold if "history-0 " in item.get("content", ""))
    assert original["references"] == early[0].response_metadata["references"]
    model.calls.clear()
    _, following = await run(client, thread, "再查一次")
    assert following[-1]["outcome"]["type"] == "success"
    assert services.memories.recall.await_count == 2
    assert any("东校区取件草稿" in m.text for m in model.calls[-1])
    assert all("history-0 " not in m.text for call in model.calls for m in call)


async def test_summary_error_ends_run_with_raw_history(agent, monkeypatch):
    client, model, _ = agent
    app = client._transport.app
    thread = await create_thread(client)
    early = await fill_history(app, thread)

    def fail(*args, **kwargs):
        raise RuntimeError("model unavailable")

    monkeypatch.setattr(type(model), "_next", fail)
    _, events = await run(client, thread, "继续跟进")
    assert events[-1]["type"] == "RUN_ERROR"
    state = await app.state.services.graph.aget_state({"configurable": {"thread_id": thread}})
    assert state.values["messages"][0].content == early[0].content


async def test_skill_directory_and_reference_read(agent):
    client, model, _ = agent
    thread = await create_thread(client)
    model.enqueue(tool_call("read_file", {"file_path": "/skills/task-publishing/SKILL.md"}))
    _, events = await run(client, thread, "怎么发布？")
    assert events[-1]["outcome"]["type"] == "success"
    assert any("/skills/task-publishing/SKILL.md" in m.text for m in model.calls[0])
    assert any(
        isinstance(m, ToolMessage) and "create_task_draft" in str(m.content)
        for m in model.calls[-1]
    )


async def test_a2ui_skill_is_loaded_on_demand(agent):
    client, model, _ = agent
    thread = await create_thread(client)
    path = "/skills/a2ui/SKILL.md"
    model.enqueue(tool_call("read_file", {"file_path": path}))
    _, events = await run(client, thread, "帮我画一张任务卡片")
    assert events[-1]["outcome"]["type"] == "success"
    initial = "\n".join(m.text for m in model.calls[0])
    assert path in initial and "---END A2UI JSON SCHEMA---" not in initial
    result = next(m.text for m in model.calls[-1] if isinstance(m, ToolMessage))
    assert "TextField" in result and "Button" in result
    assert "---END A2UI JSON SCHEMA---" in result


async def test_multi_step_comparison_reaches_final_response(agent):
    client, model, business = agent
    thread = await create_thread(client)
    for draft_id in (7, 8, 9):
        business.save(draft_id, {"title": f"草稿 {draft_id}"})
    model.enqueue(
        tool_call("list_my_task_drafts", {}, "drafts"),
        *(tool_call("get_task_draft", {"draftId": i}, f"draft-{i}") for i in (7, 8, 9)),
        AIMessage(content="三份草稿都没有填报酬。"),
    )
    _, events = await run(client, thread, "比较草稿箱里三份草稿的报酬")
    assert events[-1]["type"] == "RUN_FINISHED", events[-1]
    assert "".join(e["delta"] for e in events if e["type"] == "TEXT_MESSAGE_CONTENT") == (
        "三份草稿都没有填报酬。"
    )
    assert [m.tool_call_id for m in model.calls[-1] if isinstance(m, ToolMessage)] == [
        "drafts",
        "draft-7",
        "draft-8",
        "draft-9",
    ]
