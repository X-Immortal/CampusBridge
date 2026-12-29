from pathlib import Path

from langchain.agents import create_agent
from langchain_core.messages import AIMessage, HumanMessage, ToolMessage
from langgraph.checkpoint.memory import InMemorySaver
from scripted import ScriptedModel

from campusbridge_agent.harness.agent import conversation_window
from campusbridge_agent.skills.catalog import knowledge_backend, read_only_files

SKILL_ROOT = Path(__file__).resolve().parents[2] / "skills"


async def test_clear_old_tool_results_only_in_model_input():
    backend = knowledge_backend(SKILL_ROOT)
    model = ScriptedModel()
    graph = create_agent(
        model=model,
        middleware=[read_only_files(backend), *conversation_window(model, backend)],
        checkpointer=InMemorySaver(),
    )
    history = [HumanMessage("先看候选")]
    large_result = "候选任务：" + "A" * 90000
    calls = [
        ("answer", "ask_user", "只看仙林校区"),
        ("search", "search_open_tasks", large_result),
        ("one", "get_task_detail", "代取快递"),
        ("two", "get_task_detail", "代还图书"),
        ("three", "get_task_detail", "搬运纸箱"),
    ]
    for call_id, name, body in calls:
        history += [
            AIMessage("", tool_calls=[{"id": call_id, "name": name, "args": {}}]),
            ToolMessage(body, name=name, tool_call_id=call_id),
        ]
    config = {"configurable": {"thread_id": "clear-tools"}}
    result = await graph.ainvoke({"messages": [*history, HumanMessage("现在呢")]}, config)
    visible = {m.tool_call_id: m.text for m in model.calls[-1] if isinstance(m, ToolMessage)}
    assert "候选任务" not in visible.pop("search")
    assert visible == {key: text for key, _, text in calls if key != "search"}
    saved = {m.tool_call_id: m.text for m in result["messages"] if isinstance(m, ToolMessage)}
    assert saved == {key: text for key, _, text in calls}


async def test_short_history_keeps_original_prefix():
    backend = knowledge_backend(SKILL_ROOT)
    model = ScriptedModel()
    graph = create_agent(
        model=model, middleware=conversation_window(model, backend), checkpointer=InMemorySaver()
    )
    config = {"configurable": {"thread_id": "stable"}}
    await graph.ainvoke({"messages": [HumanMessage("第一轮")]}, config)
    prefix = model.calls[-1]
    await graph.ainvoke({"messages": [HumanMessage("第二轮")]}, config)
    assert model.calls[-1][: len(prefix)] == prefix
    assert model.calls[-1][-1].text == "第二轮"
