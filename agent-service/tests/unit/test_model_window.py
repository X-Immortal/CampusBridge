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
    for i, name in enumerate(["ask_user", "search", "get_task", "get_task", "get_task"]):
        history += [
            AIMessage("", tool_calls=[{"id": str(i), "name": name, "args": {}}]),
            ToolMessage("A" * 90000 if i == 1 else f"信息{i}", name=name, tool_call_id=str(i)),
        ]
    config = {"configurable": {"thread_id": "clear-tools"}}
    result = await graph.ainvoke({"messages": [*history, HumanMessage("现在呢")]}, config)
    body = [m.content for m in model.calls[0] if isinstance(m, ToolMessage)]
    assert body == ["信息0", "[cleared]", "信息2", "信息3", "信息4"]
    assert result["messages"][4].content == "A" * 90000


async def test_short_history_keeps_original_prefix():
    backend = knowledge_backend(SKILL_ROOT)
    model = ScriptedModel()
    graph = create_agent(
        model=model, middleware=conversation_window(model, backend), checkpointer=InMemorySaver()
    )
    config = {"configurable": {"thread_id": "stable"}}
    await graph.ainvoke({"messages": [HumanMessage("第一轮")]}, config)
    await graph.ainvoke({"messages": [HumanMessage("第二轮")]}, config)
    assert model.calls[1][: len(model.calls[0])] == model.calls[0]
