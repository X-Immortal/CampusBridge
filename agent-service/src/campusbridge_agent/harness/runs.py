"""One service-owned execution per thread, independent of the SSE subscriber."""

import asyncio
import logging
import math
from collections.abc import Awaitable, Callable, Generator
from contextlib import contextmanager, nullcontext, suppress
from dataclasses import dataclass
from uuid import UUID
from weakref import WeakValueDictionary

from ag_ui.core import (
    BaseEvent,
    RunErrorEvent,
    RunFinishedEvent,
    RunStartedEvent,
    TextMessageContentEvent,
)
from anyio import BrokenResourceError, create_memory_object_stream
from anyio.streams.memory import MemoryObjectReceiveStream, MemoryObjectSendStream
from langchain_core.messages import AIMessage
from langgraph.types import StateSnapshot

# LangSmith leaves optional trace parents untyped. This scope only disables tracing.
from langsmith import tracing_context  # pyright: ignore[reportUnknownVariableType]

from campusbridge_agent.canvas.service import CanvasService
from campusbridge_agent.errors import AgentErrorCode, ApiError
from campusbridge_agent.harness.control import close_incomplete_turn
from campusbridge_agent.harness.inputs import SteerInput, StreamInput, prepare_input, user_input
from campusbridge_agent.harness.state import (
    ExecutionState,
    graph_config,
    input_offset,
    snapshot_messages,
    unfinished,
)
from campusbridge_agent.messages import MessageMetadata
from campusbridge_agent.observability.tracing import Tracing
from campusbridge_agent.runtime import AgentGraph, AgentRuntimeContext, PreparedRun
from campusbridge_agent.threads import PendingInput, Threads
from campusbridge_agent.ui.adapter import CampusUiAgent

logger = logging.getLogger(__name__)

type Terminal = RunFinishedEvent | RunErrorEvent


@dataclass(frozen=True, slots=True)
class ActiveRun:
    context: AgentRuntimeContext
    window_id: UUID
    task: asyncio.Task[Terminal]

    def initiated_by(self, context: AgentRuntimeContext, window_id: UUID | None) -> bool:
        return self.window_id == window_id and self.context.session_id == context.session_id


@contextmanager
def maintenance(operation: str, trace_id: str) -> Generator[None]:
    """Keep independent maintenance failures out of the terminal event."""
    try:
        yield
    except Exception as exc:
        logger.warning(
            "%s failed trace_id=%s error_type=%s", operation, trace_id, type(exc).__name__
        )


class ThreadRuns:
    def __init__(
        self,
        graph: AgentGraph,
        threads: Threads,
        canvases: CanvasService,
        tracing: Tracing,
        tasks: asyncio.TaskGroup,
        on_finish: Callable[[PreparedRun], Awaitable[None]] | None = None,
    ) -> None:
        self.graph = graph
        self.threads = threads
        self.canvases = canvases
        self.tracing = tracing
        self.tasks = tasks
        self.on_finish = on_finish
        self.active: dict[str, ActiveRun] = {}
        self._locks: WeakValueDictionary[str, asyncio.Lock] = WeakValueDictionary()

    def lock(self, thread_id: str) -> asyncio.Lock:
        """Serialize admission, input delivery and checkpoint handoff within one thread."""
        return self._locks.setdefault(thread_id, asyncio.Lock())

    async def history(
        self, context: AgentRuntimeContext, window_id: UUID | None
    ) -> tuple[StateSnapshot, list[PendingInput], ExecutionState, bool]:
        """Read the checkpoint and remaining queue under the caller's thread lock."""
        thread_id = context.thread_id
        assert thread_id
        snapshot = await self.graph.aget_state(graph_config(thread_id))
        queued = await self.threads.read_after(thread_id, input_offset(snapshot))
        active = self.active.get(thread_id)
        if active:
            return snapshot, queued, ExecutionState.RUNNING, active.initiated_by(context, window_id)
        state = ExecutionState.WAITING if snapshot.interrupts else ExecutionState.IDLE
        return snapshot, queued, state, False

    async def require_idle(self, thread_id: str) -> None:
        self.require_inactive(thread_id)
        snapshot = await self.graph.aget_state(graph_config(thread_id))
        if snapshot.interrupts:
            raise ApiError(
                AgentErrorCode.INTERRUPT_PENDING, "请先处理待答问题和工具确认，或停止本次运行"
            )

    def require_inactive(self, thread_id: str) -> None:
        if thread_id in self.active:
            raise ApiError(AgentErrorCode.RUN_ALREADY_ACTIVE, "此会话正在执行")

    def _controlled_by(self, context: AgentRuntimeContext, window_id: UUID) -> ActiveRun | None:
        assert context.thread_id
        active = self.active.get(context.thread_id)
        if active and not active.initiated_by(context, window_id):
            raise ApiError(AgentErrorCode.RUN_ALREADY_ACTIVE, "只有发起窗口可以控制本次执行")
        return active

    async def steer(self, body: SteerInput, context: AgentRuntimeContext, window_id: UUID) -> str:
        thread_id = context.thread_id
        assert thread_id
        active = self._controlled_by(context, window_id)
        if not active:
            await self.require_idle(thread_id)
        if not active or not active.context.run.accepting:
            raise ApiError(AgentErrorCode.BUSINESS_CONFLICT, "当前执行已停止接收追加输入")
        run = active.context.run
        context.run.questions = run.questions
        message = user_input(
            body.messages[0] if body.messages else None, body.forwarded_props, context, steer=True
        )
        assert message.id
        await self.threads.append(thread_id, message)
        if question_id := MessageMetadata.of(message).question_id:
            run.questions.pop(question_id, None)
        return message.id

    async def start(
        self, body: StreamInput, context: AgentRuntimeContext, window_id: UUID
    ) -> MemoryObjectReceiveStream[BaseEvent]:
        thread_id = body.thread_id
        self.require_inactive(thread_id)
        snapshot = await close_incomplete_turn(self.graph, thread_id, failure="上次执行意外中断")
        replies = await self.threads.queued_replies(thread_id, input_offset(snapshot))
        context.run.surface_ids = await self.canvases.surface_ids(thread_id)
        run, message = prepare_input(body, context, snapshot, replies)
        # Admission holds the same lock as Steer. Commit before exposing RUN_STARTED.
        if message is not None:
            await self.threads.append(thread_id, message)
        run.context.run.input_lock = self.lock(thread_id)
        # A slow reader must not block tool completion, Stop or checkpoint persistence.
        sender, receiver = create_memory_object_stream[BaseEvent](math.inf)
        task = self.tasks.create_task(self._execute(run, sender))
        self.active[thread_id] = ActiveRun(run.context, window_id, task)
        return receiver

    async def stop(self, context: AgentRuntimeContext, window_id: UUID) -> bool:
        thread_id = context.thread_id
        assert thread_id
        # Signal a live task immediately, including while it holds the input lock
        # for cleanup. Only a checkpoint-only Stop competes with admission.
        guard = nullcontext() if thread_id in self.active else self.lock(thread_id)
        async with guard:
            active = self._controlled_by(context, window_id)
            if not active:
                snapshot = await self.graph.aget_state(graph_config(thread_id))
                if not snapshot.interrupts:
                    return False
                await close_incomplete_turn(self.graph, thread_id, snapshot=snapshot)
                return True
            state = active.context.run
            if not state.stoppable:
                return False
            state.stop(AgentErrorCode.RUN_CANCELLED)
            if state.in_model:
                active.task.cancel()
        terminal = await asyncio.shield(active.task)
        if isinstance(terminal, RunErrorEvent) and terminal.code == str(
            AgentErrorCode.AGENT_RUN_FAILED
        ):
            raise ApiError(AgentErrorCode.AGENT_RUN_FAILED, terminal.message)
        return True

    async def _execute(
        self, run: PreparedRun, sender: MemoryObjectSendStream[BaseEvent]
    ) -> Terminal:
        thread_id = run.input.thread_id
        state = run.context.run
        with sender:
            try:
                terminal, snapshot = await self._produce(run, sender)
                await self._finish(run, snapshot)
                if state.stop_reason:
                    terminal = RunErrorEvent(
                        code=state.stop_reason,
                        message="请刷新访问令牌"
                        if state.stop_reason == AgentErrorCode.AUTHENTICATION_REQUIRED
                        else "已停止本次会话执行",
                        usage=terminal.usage,
                    )
            except Exception as exc:
                logger.warning(
                    "Execution failed trace_id=%s error_type=%s",
                    run.context.trace_id,
                    type(exc).__name__,
                )
                terminal = RunErrorEvent(
                    code=AgentErrorCode.AGENT_RUN_FAILED, message="会话执行失败，请重试"
                )
            finally:
                del self.active[thread_id]
            with suppress(BrokenResourceError):
                sender.send_nowait(terminal)
            return terminal

    async def _produce(
        self, run: PreparedRun, sender: MemoryObjectSendStream[BaseEvent]
    ) -> tuple[Terminal, StateSnapshot | None]:
        context = run.context
        thread_id = run.input.thread_id
        state = context.run
        callbacks = self.tracing.callbacks(context.trace_id, thread_id, context.user_id)
        agent = CampusUiAgent(self.graph, context, config={"callbacks": callbacks})
        message_id = None
        tokens: list[str] = []
        terminal: Terminal | None = None
        try:
            with tracing_context(enabled=False):
                async for event in agent.events(run.input):
                    if isinstance(event, (RunFinishedEvent, RunErrorEvent)):
                        terminal = event
                        if isinstance(event, RunErrorEvent):
                            state.finish()
                        else:
                            state.accepting = False
                        continue
                    if isinstance(event, RunStartedEvent) and state.turn_started_at:
                        event.metadata = {
                            **(event.metadata or {}),
                            "turnStartedAt": state.turn_started_at,
                        }
                    if isinstance(event, TextMessageContentEvent):
                        if event.message_id != message_id:
                            message_id = event.message_id
                            tokens.clear()
                        tokens.append(event.delta)
                    with suppress(BrokenResourceError):
                        sender.send_nowait(event)
        except asyncio.CancelledError:
            if not state.stop_reason:
                raise
        except Exception as exc:
            logger.warning(
                "Agent run failed trace_id=%s error_type=%s", context.trace_id, type(exc).__name__
            )
        if terminal is None:
            state.finish()
            terminal = RunErrorEvent(
                code=AgentErrorCode.AGENT_RUN_FAILED, message="会话执行失败，请重试"
            )
        snapshot = None
        if state.final_answer_id and isinstance(terminal, RunErrorEvent):
            # A failed write can leave a previous turn's completed checkpoint in place.
            snapshot = await self.graph.aget_state(graph_config(thread_id))
            messages = snapshot_messages(snapshot)
            if messages and messages[-1].id == state.final_answer_id and not unfinished(snapshot):
                terminal = RunFinishedEvent(
                    thread_id=thread_id, run_id=run.input.run_id, usage=terminal.usage
                )
        if state.stop_reason or isinstance(terminal, RunErrorEvent):
            partial = (
                AIMessage(
                    content="".join(tokens),
                    id=message_id,
                    response_metadata=MessageMetadata().timestamped(),
                )
                if tokens and isinstance(terminal, RunErrorEvent)
                else None
            )
            snapshot = await close_incomplete_turn(
                self.graph,
                thread_id,
                partial,
                failure=terminal.message
                if isinstance(terminal, RunErrorEvent) and not state.stop_reason
                else None,
                snapshot=snapshot,
            )
        if (
            isinstance(terminal, RunFinishedEvent)
            and state.final_answer_id
            and state.duration_ms is not None
        ):
            terminal.metadata = {
                **(terminal.metadata or {}),
                "finalAnswerId": state.final_answer_id,
                "durationMs": state.duration_ms,
            }
        return terminal, snapshot

    async def _finish(self, run: PreparedRun, snapshot: StateSnapshot | None) -> None:
        context = run.context
        thread_id = run.input.thread_id
        try:
            if snapshot is None:
                snapshot = await self.graph.aget_state(graph_config(thread_id))
            await self.threads.touch(context)
        except Exception as exc:
            logger.warning(
                "Thread index update failed trace_id=%s error_type=%s",
                context.trace_id,
                type(exc).__name__,
            )
        if self.on_finish:
            with maintenance("Memory scheduling", context.trace_id):
                await self.on_finish(run)
        async with context.run.input_lock:
            if snapshot and (offset := input_offset(snapshot)):
                with maintenance("Pending input cleanup", context.trace_id):
                    await self.threads.delete_through(thread_id, offset)
            if context.run.stop_reason and (snapshot is None or snapshot.interrupts):
                await close_incomplete_turn(self.graph, thread_id, snapshot=snapshot)
