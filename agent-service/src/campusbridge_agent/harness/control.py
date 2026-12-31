from datetime import UTC, datetime
from typing import Any, NotRequired

from deepagents import DeepAgentState
from langchain.agents.middleware import AgentMiddleware, hook_config
from langchain_core.messages import AIMessage, BaseMessage, HumanMessage, ToolMessage
from langgraph.constants import END, START
from langgraph.runtime import Runtime
from langgraph.types import StateSnapshot

from campusbridge_agent.harness.state import graph_config
from campusbridge_agent.runtime import AgentGraph, AgentRuntimeContext
from campusbridge_agent.schemas import ToolStatus
from campusbridge_agent.threads import Threads


class ConversationState(DeepAgentState):
    steer_offset: NotRequired[int]


class RunControl(AgentMiddleware[ConversationState, AgentRuntimeContext, Any]):
    def __init__(self, threads: Threads) -> None:
        self.threads = threads

    @hook_config(can_jump_to=["end"])
    async def abefore_model(
        self, state: ConversationState, runtime: Runtime[AgentRuntimeContext]
    ) -> dict[str, Any] | None:
        context = runtime.context
        assert context and context.thread_id
        run = context.run
        run.approvals.clear()
        run.write_started = False
        if (run.stopping or run.authentication_required) and not run.initial:
            return {"jump_to": "end"}
        rows = await self.threads.read_after(context.thread_id, state.get("steer_offset", 0))
        messages = [row.message for row in rows]
        if run.initial:
            # Pending inputs from a previous execution precede the new request.
            messages.insert(run.preceding_inputs, run.initial)
            run.initial = None
        update: dict[str, Any] = {"messages": messages}
        if rows:
            update["steer_offset"] = rows[-1].id
        if run.stopping:
            update["jump_to"] = "end"
        return update if messages or run.stopping else None

    @hook_config(can_jump_to=["model", "end"])
    async def aafter_model(
        self, state: ConversationState, runtime: Runtime[AgentRuntimeContext]
    ) -> dict[str, Any] | None:
        context = runtime.context
        assert context and context.thread_id
        run = context.run
        message = state["messages"][-1]
        if not isinstance(message, AIMessage) or message.tool_calls:
            return None
        async with run.input_lock:
            if run.stopping:
                return {"jump_to": "end"}
            if await self.threads.read_after(context.thread_id, state.get("steer_offset", 0)):
                return {"jump_to": "model"}
            run.accepting = False
        return None


async def close_incomplete_turn(
    graph: AgentGraph,
    thread_id: str,
    partial: AIMessage | None = None,
    *,
    failure: str | None = None,
    initial: HumanMessage | None = None,
) -> StateSnapshot:
    """Retain completed work and close interrupted tool calls before a fresh inference."""
    config = graph_config(thread_id)
    snapshot = await graph.aget_state(config)
    if failure and snapshot.interrupts:
        return snapshot
    waiting = {
        item.value["tool_call_id"]: item.value.get("response_metadata", {})
        for item in snapshot.interrupts
    }
    if snapshot.next:
        await graph.aupdate_state(config, None, as_node=END)
        snapshot = await graph.aget_state(config)
    messages = snapshot.values.get("messages", [])
    last = next(
        (i for i in range(len(messages) - 1, -1, -1) if isinstance(messages[i], AIMessage)), None
    )
    extra: list[BaseMessage] = []
    if last is not None:
        answered = {m.tool_call_id for m in messages[last + 1 :] if isinstance(m, ToolMessage)}
        for call in messages[last].tool_calls:
            if call["id"] in answered:
                continue
            extra.append(
                ToolMessage(
                    "用户已停止本轮，等待中的调用已取消。"
                    if call["id"] in waiting
                    else (f"{failure}。" if failure else "用户已停止本轮。") + "未收到工具结果。",
                    name=call["name"],
                    tool_call_id=call["id"],
                    status=ToolStatus.ERROR.value,
                    response_metadata={
                        **waiting.get(call["id"], {}),
                        "createdAt": datetime.now(UTC).isoformat(),
                    },
                )
            )
    if partial and all(m.id != partial.id for m in messages):
        extra.append(partial)
    if initial:
        extra.append(initial)
    if extra:
        await graph.aupdate_state(config, {"messages": extra}, as_node=START)
        await graph.aupdate_state(config, None, as_node=END)
        snapshot = await graph.aget_state(config)
    return snapshot
