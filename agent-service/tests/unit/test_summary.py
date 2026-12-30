from pathlib import Path

from deepagents.middleware.summarization import compute_summarization_defaults
from langchain.agents import create_agent
from langchain_core.messages import AIMessage, HumanMessage, ToolMessage
from langgraph.checkpoint.memory import InMemorySaver
from scripted import ScriptedModel
from support import JWT_SECRET

from campusbridge_agent.config import Settings
from campusbridge_agent.harness.agent import rolling_summary
from campusbridge_agent.models.registry import ModelRegistry
from campusbridge_agent.skills.catalog import knowledge_backend, read_only_files

SKILL_ROOT = Path(__file__).resolve().parents[2] / "skills"


def test_gateway_model_uses_declared_window_and_shared_extraction_model():
    gateway = {"base_url": "https://example.invalid/v1", "api_key": "test-only"}
    settings = Settings(
        _env_file=None,
        agent_database_url="postgresql://localhost/test",
        jwt_secret=JWT_SECRET,
        main_agent={**gateway, "name": "campus-vision", "max_input_tokens": 250000},
        main_agent_fallback=None,
        memory_extraction=None,
        embedding={**gateway, "name": "campus-embedding"},
        embedding_dims=8,
    )
    registry = ModelRegistry.from_settings(settings)
    assert registry.main_agent.profile["max_input_tokens"] == 250000
    assert registry.memory_extraction is registry.main_agent
    assert registry.embedding.dimensions == 8
    defaults = compute_summarization_defaults(registry.main_agent)
    assert defaults["trigger"] == ("fraction", 0.85)
    assert defaults["keep"] == ("fraction", 0.1)


async def test_original_tool_results_are_preserved_between_summaries():
    backend = knowledge_backend(SKILL_ROOT)
    model = ScriptedModel()
    graph = create_agent(
        model=model,
        middleware=[read_only_files(backend), rolling_summary(model, backend)],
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
    assert visible == {key: text for key, _, text in calls}
    saved = {m.tool_call_id: m.text for m in result["messages"] if isinstance(m, ToolMessage)}
    assert saved == {key: text for key, _, text in calls}


async def test_short_history_keeps_original_prefix():
    backend = knowledge_backend(SKILL_ROOT)
    model = ScriptedModel()
    graph = create_agent(
        model=model, middleware=[rolling_summary(model, backend)], checkpointer=InMemorySaver()
    )
    config = {"configurable": {"thread_id": "stable"}}
    await graph.ainvoke({"messages": [HumanMessage("第一轮")]}, config)
    prefix = model.calls[-1]
    await graph.ainvoke({"messages": [HumanMessage("第二轮")]}, config)
    assert model.calls[-1][: len(prefix)] == prefix
    assert model.calls[-1][-1].text == "第二轮"
