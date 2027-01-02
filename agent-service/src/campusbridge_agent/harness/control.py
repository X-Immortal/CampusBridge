import asyncio
from collections.abc import Awaitable, Callable
from datetime import UTC, datetime
from typing import Any, NotRequired
from uuid import uuid4

from deepagents import DeepAgentState
from langchain.agents.middleware import AgentMiddleware, ModelRequest, ModelResponse, hook_config
from langchain_core.messages import AIMessage, BaseMessage, ToolCall, ToolMessage
from langgraph.checkpoint.base import BaseCheckpointSaver
from langgraph.checkpoint.serde.types import INTERRUPT, RESUME
from langgraph.constants import END, START
from langgraph.prebuilt.tool_node import ToolCallRequest
from langgraph.runtime import Runtime, get_runtime
from langgraph.types import Command, Interrupt, StateSnapshot

from campusbridge_agent.errors import UNCERTAIN_WRITE_NOTICE, AgentErrorCode
from campusbridge_agent.harness.approval import approval_detail
from campusbridge_agent.harness.state import (
    ApprovalDecision,
    ApprovalResume,
    graph_config,
    snapshot_messages,
)
from campusbridge_agent.messages import MessageMetadata, interrupt_value, text_blocks
from campusbridge_agent.runtime import AgentGraph, AgentRuntimeContext
from campusbridge_agent.schemas import ToolStatus
from campusbridge_agent.threads import Threads
from campusbridge_agent.tools.common import result_message
from campusbridge_agent.tools.registry import WRITE_TOOLS


class ConversationState(DeepAgentState):
    input_offset: NotRequired[int]
    unfinished: NotRequired[bool]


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
        run.resuming.clear()
        run.approvals.clear()
        if run.stop_reason:
            return {"jump_to": "end"}
        rows = await self.threads.read_after(context.thread_id, state.get("input_offset", 0))
        if run.stop_reason:
            return {"jump_to": "end"}
        if not rows:
            return None
        return {
            "messages": [row.message for row in rows],
            "input_offset": rows[-1].sequence,
            "unfinished": True,
        }

    async def awrap_model_call(
        self,
        request: ModelRequest[AgentRuntimeContext],
        handler: Callable[[ModelRequest[AgentRuntimeContext]], Awaitable[ModelResponse[Any]]],
    ) -> ModelResponse[Any]:
        context = request.runtime.context
        assert context
        if context.run.stop_reason:
            raise asyncio.CancelledError
        context.run.in_model = True
        try:
            return await handler(request)
        except Exception:
            # LangGraph persists the error before the stream reports it.
            context.run.finish()
            raise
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
        if context.run.stop_reason:
            return cancelled_result(call, context.run.resuming.get(call["id"]))
        approval = context.run.approvals.get(call["id"])
        if approval and approval.type == ApprovalDecision.APPROVE:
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
                [(INTERRUPT, ()), (RESUME, [approval.wire()])],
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
        if run.stop_reason:
            return {"jump_to": "end"}
        message = state["messages"][-1]
        if not isinstance(message, AIMessage) or message.tool_calls:
            return None
        phases = {phase for phase, text in text_blocks(message.content) if text}
        if phases == {"commentary"}:
            return {"jump_to": "model"}
        async with run.input_lock:
            if run.stop_reason:
                return {"jump_to": "end"}
            pending = await self.threads.has_after(context.thread_id, state.get("input_offset", 0))
            # Stop can signal a running task while the queue query is in flight.
            if run.stop_reason:
                return {"jump_to": "end"}
            if pending:
                return {"jump_to": "model"}
            run.final_answer_id = message.id
            run.finish()
        if not run.turn_started_at:
            return {"unfinished": False}
        elapsed = datetime.now(UTC) - datetime.fromisoformat(run.turn_started_at)
        run.duration_ms = max(0, int(elapsed.total_seconds() * 1000))
        # Replace the same message by ID in the checkpoint that closes the turn.
        metadata = {**message.response_metadata, "durationMs": run.duration_ms}
        final = message.model_copy(update={"response_metadata": metadata})
        return {"unfinished": False, "messages": [final]}


def cancelled_result(call: ToolCall, pending: Interrupt | None = None) -> ToolMessage:
    assert call["id"]
    metadata = MessageMetadata()
    if pending and (value := interrupt_value(pending))["type"] == "ask_user":
        data = value["response_metadata"]
        metadata.question = data["question"]
        metadata.question_id = data["questionId"]
    return ToolMessage(
        "本轮已停止，等待中的调用已取消。" if pending else "本轮已停止，工具未执行。",
        id=str(uuid4()),
        name=call["name"],
        tool_call_id=call["id"],
        status=ToolStatus.ERROR.value,
        response_metadata=metadata.timestamped(),
    )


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
    result.response_metadata.update(MessageMetadata().timestamped())
    return result


async def record_incomplete_tools(
    graph: AgentGraph, snapshot: StateSnapshot, failure: str | None
) -> bool:
    """Commit missing results before END clears the tasks and their interrupts."""
    missing = [
        task
        for task in snapshot.tasks
        if task.name == "tools" and task.result is None and (not task.interrupts or not failure)
    ]
    if not missing:
        return False
    # LangGraph leaves the saver's channel version type unspecified.
    saver = graph.checkpointer  # pyright: ignore[reportUnknownMemberType, reportUnknownVariableType]
    assert isinstance(saver, BaseCheckpointSaver)
    checkpoint = await saver.aget_tuple(snapshot.config)
    assert checkpoint
    approved: dict[str, ApprovalResume] = {}
    for task_id, channel, value in checkpoint.pending_writes or ():
        if channel != RESUME:
            continue
        match value:
            case [{"type": "approve"} as marker]:
                approved[task_id] = ApprovalResume.model_validate(marker)
            case _:
                continue
    origin = next(m for m in reversed(snapshot_messages(snapshot)) if isinstance(m, AIMessage))
    for task in missing:
        # create_agent dispatches one Send per tool call. Its path contains the
        # original call index, even when siblings have already returned.
        index = task.path[1]  # pyright: ignore[reportUnknownMemberType, reportUnknownVariableType]
        assert isinstance(index, int)
        call = origin.tool_calls[index]
        result = (
            cancelled_result(call, task.interrupts[0])
            if task.interrupts
            else interrupted_result(call, failure or "上次执行意外中断")
        )
        if task.id in approved:
            panel = approval_detail(
                result.tool_call_id, call["name"], call["args"], approved[task.id].target
            )
            result.response_metadata.update(
                MessageMetadata(approval=panel, decision=ApprovalDecision.APPROVE).wire()
            )
        await saver.aput_writes(snapshot.config, [("messages", [result])], task.id)
    return True


async def close_incomplete_turn(
    graph: AgentGraph,
    thread_id: str,
    partial: AIMessage | None = None,
    *,
    failure: str | None = None,
    snapshot: StateSnapshot | None = None,
) -> StateSnapshot:
    """Retain completed work and close interrupted tool calls before a fresh inference."""
    config = graph_config(thread_id)
    if snapshot is None:
        snapshot = await graph.aget_state(config)
    if snapshot.next and (failure or snapshot.interrupts):
        changed = await record_incomplete_tools(graph, snapshot, failure)
        if failure and snapshot.interrupts:
            return await graph.aget_state(config) if changed else snapshot
    # Even a fully completed step may have writes awaiting the next checkpoint.
    if snapshot.tasks:
        await graph.aupdate_state(config, None, as_node=END)
        snapshot = await graph.aget_state(config)
    messages = snapshot_messages(snapshot)
    last = next(
        (i for i in range(len(messages) - 1, -1, -1) if isinstance(messages[i], AIMessage)), None
    )
    extra: list[BaseMessage] = []
    if last is not None:
        answered = {m.tool_call_id for m in messages[last + 1 :] if isinstance(m, ToolMessage)}
        origin = messages[last]
        assert isinstance(origin, AIMessage)
        for call in origin.tool_calls:
            if call["id"] in answered:
                continue
            extra.append(interrupted_result(call, failure) if failure else cancelled_result(call))
    if partial and all(m.id != partial.id for m in messages):
        extra.append(partial)
    if extra:
        await graph.aupdate_state(config, {"messages": extra, "unfinished": True}, as_node=START)
        await graph.aupdate_state(config, None, as_node=END)
        snapshot = await graph.aget_state(config)
    return snapshot
