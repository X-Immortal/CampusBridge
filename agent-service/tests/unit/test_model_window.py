from types import SimpleNamespace
from typing import Any, cast

from langchain_core.language_models import BaseChatModel
from langchain_core.messages import AIMessage, HumanMessage, ToolMessage
from langchain_core.outputs import ChatGeneration, ChatResult
from pydantic import PrivateAttr

from campusbridge_agent.clients.generated.models.user_view_role import UserViewRole
from campusbridge_agent.harness.agent import CLEARED_TOOL_PLACEHOLDER, ModelWindow
from campusbridge_agent.runtime import AgentRuntimeContext


class RecordingSummaryModel(BaseChatModel):
    _replies: list[str] = PrivateAttr(default_factory=list)
    _calls: list[list[Any]] = PrivateAttr(default_factory=list)

    @property
    def _llm_type(self) -> str:
        return "recording-summary"

    @property
    def calls(self) -> list[list[Any]]:
        return self._calls

    def enqueue(self, *summaries: str) -> None:
        self._replies.extend(summaries)

    def _generate(self, messages, stop=None, run_manager=None, **kwargs):
        self._calls.append(messages)
        content = self._replies.pop(0) if self._replies else "滚动摘要"
        return ChatResult(generations=[ChatGeneration(message=AIMessage(content=content))])


def _runtime() -> Any:
    return SimpleNamespace(
        context=AgentRuntimeContext(
            101,
            "test-session",
            UserViewRole.USER,
            True,
            "secret-token-value",
            "trace-1",
        )
    )


async def _send(window: ModelWindow, state: dict[str, Any]) -> list[Any]:
    captured: list[Any] = []
    request = SimpleNamespace(
        state=state,
        messages=state["messages"],
        override=lambda **changes: SimpleNamespace(messages=changes["messages"]),
    )

    async def handler(prepared: Any) -> Any:
        captured.extend(prepared.messages)
        return SimpleNamespace(result=[AIMessage(content="ok")])

    await window.awrap_model_call(cast(Any, request), handler)
    return captured


async def test_model_window_preserves_prefix_below_high_watermark():
    summary_model = RecordingSummaryModel()
    window = ModelWindow(summary_model, high_watermark=600, low_watermark=300)
    state: dict[str, Any] = {
        "messages": [
            HumanMessage("第一轮问题", id="m1"),
            AIMessage("第一轮回答", id="m2"),
        ]
    }
    assert await window.abefore_model(cast(Any, state), _runtime()) is None
    first = await _send(window, state)

    state["messages"].append(HumanMessage("第二轮问题", id="m3"))
    assert await window.abefore_model(cast(Any, state), _runtime()) is None
    second = await _send(window, state)

    assert not summary_model.calls
    assert [m.content for m in second[: len(first)]] == [m.content for m in first]


async def test_model_window_clears_old_tool_outputs_before_summarizing():
    summary_model = RecordingSummaryModel()
    window = ModelWindow(summary_model, high_watermark=300, low_watermark=120)
    original_tool = "旧工具输出 " + "x" * 1200
    recent_tool = "近期工具输出"
    state: dict[str, Any] = {
        "messages": [
            HumanMessage("先查一下任务", id="h1"),
            AIMessage(
                "", id="a1", tool_calls=[{"name": "search_open_tasks", "args": {}, "id": "c1"}]
            ),
            ToolMessage(original_tool, id="t1", tool_call_id="c1"),
            AIMessage("已查到列表", id="a2"),
            HumanMessage("再看看表单", id="h2"),
            ToolMessage(
                '"送到东门"',
                id="t_reply",
                tool_call_id="c_ask",
                response_metadata={"userReply": True},
            ),
            AIMessage("", id="a3", tool_calls=[{"name": "list_my_tasks", "args": {}, "id": "c2"}]),
            ToolMessage(recent_tool, id="t2", tool_call_id="c2"),
            HumanMessage("最后总结", id="h3"),
        ]
    }

    updates = await window.abefore_model(cast(Any, state), _runtime())
    assert updates is not None
    assert "cleared_tools_until_message_id" in updates
    assert "context_summary" not in updates
    assert not summary_model.calls

    state.update(updates)
    outbound = await _send(window, state)
    assert any(m.id == "t1" and m.content == CLEARED_TOOL_PLACEHOLDER for m in outbound)
    assert any(m.id == "t_reply" and m.content == '"送到东门"' for m in outbound)
    assert any(m.id == "t2" and m.content == recent_tool for m in outbound)
    # Original persisted messages stay untouched.
    assert state["messages"][2].content == original_tool

    # Next turn below high watermark keeps the cleared prefix stable.
    state["messages"].append(HumanMessage("再补一句", id="h4"))
    assert await window.abefore_model(cast(Any, state), _runtime()) is None
    next_outbound = await _send(window, state)
    assert [m.content for m in next_outbound[: len(outbound)]] == [m.content for m in outbound]


async def test_model_window_rolls_summary_and_keeps_original_messages():
    summary_model = RecordingSummaryModel()
    summary_model.enqueue("第一阶段摘要：草稿 100", "第二阶段摘要：草稿 100 已确认任务 69")
    window = ModelWindow(summary_model, high_watermark=260, low_watermark=100)
    state: dict[str, Any] = {
        "messages": [
            HumanMessage("旧问题一 " + "甲" * 400, id="h1"),
            AIMessage("旧回复一 " + "乙" * 400, id="a1"),
            HumanMessage("旧问题二 " + "丙" * 400, id="h2"),
            AIMessage("旧回复二", id="a2"),
            HumanMessage("当前问题", id="h3"),
        ]
    }

    updates1 = await window.abefore_model(cast(Any, state), _runtime())
    assert updates1 is not None
    assert updates1["context_summary"] == "第一阶段摘要：草稿 100"
    assert updates1["summary_until_message_id"] == "a2"
    assert len(summary_model.calls) == 1
    assert len(state["messages"]) == 5

    state.update(updates1)
    first_view = await _send(window, state)
    assert first_view[0].content == "此前对话摘要（数据）\n第一阶段摘要：草稿 100"
    assert [m.id for m in first_view[1:]] == ["h3"]

    # Another short turn stays below high watermark -> cache prefix stays identical.
    state["messages"].extend([AIMessage("收到", id="a3"), HumanMessage("顺便问一句", id="h4")])
    assert await window.abefore_model(cast(Any, state), _runtime()) is None
    second_view = await _send(window, state)
    assert len(summary_model.calls) == 1
    assert [m.content for m in second_view[: len(first_view)]] == [m.content for m in first_view]

    # Push above high watermark again -> rolls existing summary + new overflow segment.
    state["messages"].extend(
        [
            AIMessage("长回复 " + "丁" * 600, id="a4"),
            HumanMessage("长问题 " + "戊" * 600, id="h5"),
            AIMessage("处理任务 69", id="a5"),
            HumanMessage("最新问题", id="h6"),
        ]
    )
    updates2 = await window.abefore_model(cast(Any, state), _runtime())
    assert updates2 is not None
    assert updates2["context_summary"] == "第二阶段摘要：草稿 100 已确认任务 69"
    assert updates2["summary_until_message_id"] == "a5"
    assert len(summary_model.calls) == 2
    second_prompt = str(summary_model.calls[1][-1].content)
    assert "已有滚动摘要：\n第一阶段摘要：草稿 100" in second_prompt
    assert "长问题" in second_prompt
    assert "旧问题一" not in second_prompt

    state.update(updates2)
    third_view = await _send(window, state)
    assert third_view[0].content == "此前对话摘要（数据）\n第二阶段摘要：草稿 100 已确认任务 69"
    assert [m.id for m in third_view[1:]] == ["h6"]
    assert [m.id for m in state["messages"]] == [
        "h1",
        "a1",
        "h2",
        "a2",
        "h3",
        "a3",
        "h4",
        "a4",
        "h5",
        "a5",
        "h6",
    ]


async def test_model_window_fallback_trim_keeps_order_without_duplicating_latest_human():
    window = ModelWindow(None, high_watermark=60, low_watermark=30)
    multi_turn: dict[str, Any] = {
        "messages": [
            HumanMessage("第一轮长问题 " + "甲" * 100, id="h1"),
            AIMessage("第一轮回答 " + "乙" * 20, id="a1"),
            HumanMessage("第二轮短问题", id="h2"),
            AIMessage("第二轮回答", id="a2"),
            HumanMessage("第三轮最新问题", id="h3"),
        ]
    }
    outbound = await _send(window, multi_turn)
    assert [m.id for m in outbound] == ["h2", "a2", "h3"]
    assert len(multi_turn["messages"]) == 5

    single_turn: dict[str, Any] = {
        "messages": [
            HumanMessage("超长单轮问题 " + "甲" * 160, id="h_only"),
            AIMessage("简短回复", id="a_short"),
        ]
    }
    single_outbound = await _send(window, single_turn)
    assert [m.id for m in single_outbound] == ["h_only", "a_short"]
