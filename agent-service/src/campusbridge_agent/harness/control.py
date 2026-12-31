import asyncio
from collections.abc import Awaitable, Callable
from datetime import UTC, datetime
from typing import Any, NotRequired
from uuid import uuid4

from deepagents import DeepAgentState
from langchain.agents.middleware import AgentMiddleware, ModelRequest, ModelResponse, hook_config
from langchain_core.messages import AIMessage, BaseMessage, HumanMessage, ToolCall, ToolMessage
from langgraph.checkpoint.base import BaseCheckpointSaver
from langgraph.checkpoint.serde.types import INTERRUPT, RESUME
from langgraph.constants import END, START
from langgraph.prebuilt.tool_node import ToolCallRequest
from langgraph.runtime import Runtime, get_runtime
from langgraph.types import Command, StateSnapshot

from campusbridge_agent.errors import UNCERTAIN_WRITE_NOTICE, AgentErrorCode
from campusbridge_agent.harness.state import ApprovalDecision, graph_config
from campusbridge_agent.runtime import AgentGraph, AgentRuntimeContext
from campusbridge_agent.schemas import ToolStatus
from campusbridge_agent.threads import Threads
from campusbridge_agent.tools.common import result_message
from campusbridge_agent.tools.registry import WRITE_TOOLS
from campusbridge_agent.ui.interrupts import approval_detail


class ConversationState(DeepAgentState):
    steer_offset: NotRequired[int]


class RunControl(AgentMiddleware[ConversationState, AgentRuntimeContext, Any]):
    def __init__(self, threads: Threads, checkpointer: BaseCheckpointSaver[Any]) -> None:
        self.threads = threads
        self.checkpointer = checkpointer

    @hook_config(can_jump_to=["end"])
    async def abefore_model(
        self, state: ConversationState, runtime: Runtime[AgentRuntimeContext]
    ) -> dict[str, object] | None:
        context = runtime.context
        assert context and context.thread_id
        run = context.run
        run.approvals.clear()
        if run.authentication_required or (run.stopping and not run.initial):
            return {"jump_to": "end"}
        rows = await self.threads.read_after(context.thread_id, state.get("steer_offset", 0))
        messages = [row.message for row in rows]
        if run.initial:
            # Pending inputs from a previous execution precede the new request.
            messages.insert(run.preceding_inputs, run.initial)
            run.initial = None
        update: dict[str, object] = {"messages": messages}
        if rows:
            update["steer_offset"] = rows[-1].id
        if run.stopping:
            update["jump_to"] = "end"
        return update if messages or run.stopping else None

    async def awrap_model_call(
        self,
        request: ModelRequest[AgentRuntimeContext],
        handler: Callable[[ModelRequest[AgentRuntimeContext]], Awaitable[ModelResponse[Any]]],
    ) -> ModelResponse[Any]:
        context = request.runtime.context
        assert context
        if context.run.stopping:
            raise asyncio.CancelledError
        context.run.in_model = True
        try:
            return await handler(request)
        finally:
            context.run.in_model = False

    async def awrap_tool_call(
        self,
        request: ToolCallRequest,
        handler: Callable[[ToolCallRequest], Awaitable[ToolMessage | Command[Any]]],
    ) -> ToolMessage | Command[Any]:
        runtime = get_runtime(AgentRuntimeContext)
        context = runtime.context
        assert context
        call = request.tool_call
        assert call["id"]
        if context.run.stopping or context.run.authentication_required:
            return ToolMessage(
                "登录已失效，工具未执行。"
                if context.run.authentication_required
                else "本次执行已停止，工具未执行。",
                name=call["name"],
                tool_call_id=call["id"],
                status=ToolStatus.ERROR.value,
            )
        if context.run.approvals.get(call["id"]) == ApprovalDecision.APPROVE:
            # An ID-keyed LangGraph resume is in memory until the tool returns.
            # Retire the prompt before dispatch so a crash cannot offer it again.
            info = runtime.execution_info
            assert info and context.thread_id
            await self.checkpointer.aput_writes(
                {
                    "configurable": {
                        "thread_id": context.thread_id,
                        "checkpoint_ns": "",
                        "checkpoint_id": info.checkpoint_id,
                    }
                },
                [(INTERRUPT, ()), (RESUME, [{"type": ApprovalDecision.APPROVE.value}])],
                info.task_id,
            )
        return await handler(request)

    @hook_config(can_jump_to=["model", "end"])
    async def aafter_model(
        self, state: ConversationState, runtime: Runtime[AgentRuntimeContext]
    ) -> dict[str, object] | None:
        context = runtime.context
        assert context and context.thread_id
        run = context.run
        if run.stopping:
            return {"jump_to": "end"}
        message = state["messages"][-1]
        if not isinstance(message, AIMessage) or message.tool_calls:
            return None
        async with run.input_lock:
            if run.stopping:
                return {"jump_to": "end"}
            if await self.threads.has_after(context.thread_id, state.get("steer_offset", 0)):
                return {"jump_to": "model"}
            run.accepting = False
        return None


def interrupted_result(call: ToolCall, reason: str) -> ToolMessage:
    assert call["id"]
    message = f"{reason}。未收到工具结果。"
    writing = call["name"] in WRITE_TOOLS
    result = result_message(
        call["id"],
        {
            "code": AgentErrorCode.AGENT_RUN_FAILED,
            "message": message + UNCERTAIN_WRITE_NOTICE if writing else message,
            **({"outcome": "unknown"} if writing else {}),
        },
        status=ToolStatus.ERROR,
    )
    result.id = str(uuid4())
    result.name = call["name"]
    result.response_metadata["createdAt"] = datetime.now(UTC).isoformat()
    return result


async def record_incomplete_tools(graph: AgentGraph, snapshot: StateSnapshot, reason: str) -> bool:
    """Complete only orphaned tool tasks in the interrupted LangGraph step."""
    missing = [
        task
        for task in snapshot.tasks
        if task.name == "tools" and not task.interrupts and task.result is None
    ]
    if not missing:
        return False
    # LangGraph leaves the saver's channel version type unspecified.
    saver = graph.checkpointer  # pyright: ignore[reportUnknownMemberType, reportUnknownVariableType]
    assert isinstance(saver, BaseCheckpointSaver)
    checkpoint = await saver.aget_tuple(snapshot.config)
    assert checkpoint
    approved = {
        task_id
        for task_id, channel, value in checkpoint.pending_writes or ()
        if channel == RESUME and value == [{"type": ApprovalDecision.APPROVE.value}]
    }
    origin = next(m for m in reversed(snapshot.values["messages"]) if isinstance(m, AIMessage))
    for task in missing:
        # create_agent dispatches one Send per tool call. Its path contains the
        # original call index, even when siblings have already returned.
        index = task.path[1]  # pyright: ignore[reportUnknownMemberType, reportUnknownVariableType]
        assert isinstance(index, int)
        call = origin.tool_calls[index]
        result = interrupted_result(call, reason)
        if task.id in approved:
            panel = approval_detail(result.tool_call_id, call["name"], call["args"])
            result.response_metadata.update(
                approval=panel.model_dump(mode="json", by_alias=True),
                decision=ApprovalDecision.APPROVE.value,
            )
        await saver.aput_writes(snapshot.config, [("messages", [result])], task.id)
    return True


async def close_incomplete_turn(
    graph: AgentGraph,
    thread_id: str,
    partial: AIMessage | None = None,
    *,
    failure: str | None = None,
    initial: HumanMessage | None = None,
    snapshot: StateSnapshot | None = None,
) -> StateSnapshot:
    """Retain completed work and close interrupted tool calls before a fresh inference."""
    config = graph_config(thread_id)
    if snapshot is None:
        snapshot = await graph.aget_state(config)
    if snapshot.next and (failure or snapshot.interrupts):
        changed = await record_incomplete_tools(graph, snapshot, failure or "上次执行意外中断")
        if failure and snapshot.interrupts:
            return await graph.aget_state(config) if changed else snapshot
    waiting = {
        item.value["tool_call_id"]: item.value.get("response_metadata", {})
        for item in snapshot.interrupts
    }
    # Even a fully completed step may have writes awaiting the next checkpoint.
    if snapshot.tasks:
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
            if failure:
                extra.append(interrupted_result(call, failure))
                continue
            extra.append(
                ToolMessage(
                    "用户已停止本轮，等待中的调用已取消。"
                    if call["id"] in waiting
                    else "用户已停止本轮。未收到工具结果。",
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
