import json
from base64 import b64decode

import httpx2
from langchain_core.messages import AIMessage, HumanMessage, ToolMessage
from langgraph.channels.delta import DeltaChannel
from scripted import (
    PREFIX,
    BusinessStub,
    ScriptedModel,
    app_with_model,
    create_thread,
    fill_history,
    finished,
    http_client,
    question_call,
    run,
    thread_detail,
    tool_call,
)
from support import PNG, auth_headers, business_id


async def test_input_headers_stay_stable_across_tools_and_turns(agent):
    client, model, _ = agent
    thread = await create_thread(client)
    model.enqueue(tool_call("list_my_task_drafts", {}, "drafts"))
    await run(client, thread, "帮我看看", headers=auth_headers(verified=False))
    model.enqueue(question_call())
    await run(client, thread, "继续看看", headers=auth_headers(verified=True))
    stopped = await client.post(f"{PREFIX}/threads/{thread}/stop", headers=auth_headers())
    assert stopped.json()["data"]["cancelled"]
    await run(client, thread, forwardedProps={"continue": True})
    await run(client, thread, "下一步")
    assert len(model.calls) == 5
    for before, after in zip(model.calls, model.calls[1:], strict=False):
        assert [(m.type, m.content) for m in before] == [
            (m.type, m.content) for m in after[: len(before)]
        ]
    for call in model.calls:
        assert "currentTime" not in str(call)
        assert "Bearer " not in str(call)
    assert model.calls[0][-1].text.endswith("帮我看看")
    assert isinstance(model.calls[1][-1], ToolMessage)
    headers = [
        json.loads(m.text.split("\n", 1)[0])
        for m in model.calls[-1]
        if m.response_metadata.get("verified") is not None
    ]
    assert [h["verified"] for h in headers] == [False, True, True, True]
    assert all(h["createdAt"].endswith("+08:00") for h in headers)
    assert (
        len(
            [
                i
                for i in (await thread_detail(client, thread))["timeline"]
                if i.get("role") == "user"
            ]
        )
        == 3
    )
    state = await client._transport.app.state.services.graph.aget_state(
        {"configurable": {"thread_id": thread}}
    )
    assert "currentTime" not in str(state.values["messages"])


async def test_rolling_summary_preserves_history_and_reuses_summary(agent):
    client, model, _ = agent
    services = client._transport.app.state.services
    thread = await create_thread(client)
    config = {"configurable": {"thread_id": thread}}
    early = await fill_history(services, thread)
    model.enqueue(
        AIMessage(content="历史摘要：用户此前讨论过东校区取件草稿"),
        tool_call("list_notifications", {"unreadOnly": True}, "notices"),
        tool_call("list_my_task_drafts", {}, "drafts"),
    )
    _, events = await run(client, thread, "帮我看看")
    assert finished(events), events[-1]
    assert "东校区取件草稿" not in str(events)
    assert "history-0 " not in str(events)
    summary_input = next(m.text for call in model.calls for m in call if "history-0 " in m.text)
    assert (
        "2026-04-27T10:00:00+08:00" in summary_input and "cb://draft/42?version=3" in summary_input
    )
    summary_call, *turns = model.calls
    assert summary_call[0].text == turns[0][0].text
    assert any(m.text.endswith("帮我看看") for m in summary_call)
    assert len(turns) == 3
    assert {m.tool_call_id for m in turns[-1] if isinstance(m, ToolMessage)} == {
        "notices",
        "drafts",
    }
    for call in turns:
        assert all("history-0 " not in m.text for m in call)
        assert any("东校区取件草稿" in m.text for m in call)
        assert any("createdAt" in m.text and m.text.endswith("帮我看看") for m in call)

    saved = (await services.graph.aget_state(config)).values["messages"]
    assert [m.content for m in saved[: len(early)]] == [m.content for m in early]
    cold = (
        await client.get(
            f"{PREFIX}/threads/{thread}",
            params={"limit": 100},
            headers=auth_headers(),
        )
    ).json()["data"]["timeline"]
    original = next(item for item in cold if "history-0 " in item.get("content", ""))
    assert original["content"] == early[0].text
    model.calls.clear()
    _, following = await run(client, thread, "再查一次")
    assert finished(following)
    assert any("东校区取件草稿" in m.text for m in model.calls[-1])
    assert all("history-0 " not in m.text for call in model.calls for m in call)


async def test_summary_error_ends_run_with_raw_history(agent, monkeypatch):
    client, model, _ = agent
    app = client._transport.app
    thread = await create_thread(client)
    early = await fill_history(app.state.services, thread)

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
    assert finished(events)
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
    assert finished(events)
    initial = "\n".join(m.text for m in model.calls[0])
    assert path in initial and "---END A2UI JSON SCHEMA---" not in initial
    result = next(m.text for m in model.calls[-1] if isinstance(m, ToolMessage))
    assert "TextField" in result and "Button" in result
    assert "---END A2UI JSON SCHEMA---" in result


async def test_archived_messages_are_searchable_only_in_their_own_thread(agent, settings):
    client, model, _ = agent
    thread = await create_thread(client)
    app = client._transport.app
    for n in (1, 2):
        await fill_history(app.state.services, thread)
        model.enqueue(AIMessage(f"摘要 {n}"), AIMessage("完成"))
        _, events = await run(client, thread, f"在这里标记第{n}批")
        assert events[-1]["type"] == "RUN_FINISHED"
        assert f"摘要 {n}" not in str(events)
    state = await app.state.services.graph.aget_state({"configurable": {"thread_id": thread}})
    (path,) = [key for key in state.values["files"] if key.endswith(".md")]
    assert any(path in msg.text for msg in model.calls[-1])
    model = ScriptedModel()
    app = app_with_model(settings, model, BusinessStub())
    async with app.router.lifespan_context(app), http_client(app) as client:
        model.enqueue(
            tool_call("ls", {"path": "/"}, "folders"),
            tool_call("glob", {"path": "/skills/", "pattern": "**/SKILL.md"}, "skills"),
            tool_call(
                "grep", {"pattern": "history-0 ", "path": path, "output_mode": "content"}, "find"
            ),
            tool_call("read_file", {"file_path": path, "offset": 1, "limit": 4}, "read"),
            tool_call("grep", {"pattern": "missing-text", "path": path}, "missing"),
            AIMessage("已找到原文"),
        )
        _, events = await run(client, thread, "查一下最早的说明")
        assert events[-1]["type"] == "RUN_FINISHED"
        results = {m.tool_call_id: m.text for m in model.calls[-1] if isinstance(m, ToolMessage)}
        assert "/conversation_history/" in results["folders"]
        assert "/skills/task-publishing/SKILL.md" in results["skills"]
        assert results["find"].count("history-0 ") == 2
        assert "history-0 " in results["read"]
        receipts = {
            e["toolCallId"]: e["content"] for e in events if e["type"] == "TOOL_CALL_RESULT"
        }
        assert set(receipts) == set(results)
        assert "未找到" in receipts["missing"]
        assert "history-0 aaaa" not in str(events) and "task-publishing" not in str(events)
        items = (await thread_detail(client, thread))["timeline"]
        assert receipts == {
            i["toolCallId"]: i["content"] for i in items if i["kind"] == "tool_result"
        }
        other = await create_thread(client)
        model.enqueue(tool_call("read_file", {"file_path": path}))
        _, events = await run(client, other, "查看资料")
        assert "history-0 " not in str(events)
        assert next(m for m in model.calls[-1] if isinstance(m, ToolMessage)).status == "error"


async def test_summary_sees_images_and_history_can_reopen_the_original(agent, settings):
    client, model, business = agent
    app = client._transport.app
    business.routes[("GET", f"/users/{business_id(42)}/avatar")] = httpx2.Response(
        200, content=b64decode(PNG), headers={"Content-Type": "image/png"}
    )
    model.enqueue(tool_call("read_user_avatar", {"userId": business_id(42)}, "avatar"))
    thread = await create_thread(client)
    photo = {"type": "image", "source": {"type": "data", "mimeType": "image/png", "value": PNG}}
    await run(client, thread, [photo])
    await fill_history(app.state.services, thread)
    model.calls.clear()
    model.enqueue(AIMessage("照片里有一张纸条"), AIMessage("好的"))
    _, events = await run(client, thread, [photo])
    assert events[-1]["type"] == "RUN_FINISHED", events[-1]
    assert [m.type for m in model.calls[0] if PNG in str(m.content)] == ["human", "tool", "human"]
    assert [m.type for m in model.calls[-1] if PNG in str(m.content)] == ["human"]
    assert PNG not in str(events) and "照片里有一张纸条" not in str(events)
    state = await app.state.services.graph.aget_state({"configurable": {"thread_id": thread}})
    (media,) = [key for key in state.values["files"] if "/media/" in key]
    model = ScriptedModel()
    cold = app_with_model(settings, model, BusinessStub())
    async with cold.router.lifespan_context(cold), http_client(cold) as client:
        model.enqueue(tool_call("read_file", {"file_path": media}, "open"))
        _, events = await run(client, thread, "当时的纸条是什么颜色？")
        receipt = next(e["content"] for e in events if e["type"] == "TOOL_CALL_RESULT")
        assert receipt == "已查看历史图片" and PNG not in str(events)
        picture = next(m for m in model.calls[-1] if isinstance(m, ToolMessage))
        assert PNG in str(picture.content_blocks)
        items = (await thread_detail(client, thread))["timeline"]
        assert any(i.get("content") == [photo] for i in items)
        assert (
            next(i for i in items if i["kind"] == "tool_result" and i["toolCallId"] == "open")[
                "content"
            ]
            == receipt
        )


async def test_delta_history_preserves_message_updates_across_snapshots(app):
    graph = app.state.services.graph
    assert isinstance(graph.channels["messages"], DeltaChannel)
    async with http_client(app) as client:
        thread = await create_thread(client)
    config = {"configurable": {"thread_id": thread}}
    await graph.aupdate_state(
        config, {"messages": [HumanMessage("最初", id="first")]}, as_node="__start__"
    )
    assert (await graph.aget_state(config)).values["messages"][0].text == "最初"
    size = graph.channels["messages"].snapshot_frequency
    for i in range(size + 2):
        msg = HumanMessage("修正", id="first") if i == 1 else AIMessage(str(i), id=str(i))
        await graph.aupdate_state(config, {"messages": [msg]}, as_node="__start__")
    history = (await graph.aget_state(config)).values["messages"]
    assert history[0].text == "修正"
    assert [m.text for m in history[1:]] == [str(i) for i in range(size + 2) if i != 1]


async def test_multi_step_comparison_reaches_final_response(agent):
    client, model, business = agent
    thread = await create_thread(client)
    for draft_id in (7, 8, 9):
        business.save(business_id(draft_id), {"title": f"草稿 {draft_id}"})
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
