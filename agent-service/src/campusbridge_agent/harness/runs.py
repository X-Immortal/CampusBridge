"""One service-owned execution per thread, independent of the SSE subscriber."""

import asyncio
import logging
import math
from collections.abc import Awaitable, Callable
from contextlib import nullcontext, suppress
from dataclasses import dataclass
from datetime import UTC, datetime
from uuid import UUID
from weakref import WeakValueDictionary

from ag_ui.core import BaseEvent, RunErrorEvent, RunFinishedEvent, TextMessageContentEvent
from anyio import BrokenResourceError, create_memory_object_stream
from anyio.streams.memory import MemoryObjectReceiveStream, MemoryObjectSendStream
from langchain_core.messages import AIMessage
from langgraph.types import StateSnapshot

# LangSmith leaves optional trace parents untyped. This scope only disables tracing.
from langsmith import tracing_context  # pyright: ignore[reportUnknownVariableType]
from sqlalchemy.exc import SQLAlchemyError

from campusbridge_agent.errors import AgentErrorCode, ApiError
from campusbridge_agent.harness.control import close_incomplete_turn
from campusbridge_agent.harness.state import graph_config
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


class ThreadRuns:
    def __init__(
        self,
        graph: AgentGraph,
        threads: Threads,
        tracing: Tracing,
        tasks: asyncio.TaskGroup,
        on_finish: Callable[[PreparedRun], Awaitable[None]] | None = None,
    ) -> None:
        self.graph = graph
        self.threads = threads
        self.tracing = tracing
        self.tasks = tasks
        self.on_finish = on_finish
        self.active: dict[str, ActiveRun] = {}
        self._locks: WeakValueDictionary[str, asyncio.Lock] = WeakValueDictionary()

    def lock(self, thread_id: str) -> asyncio.Lock:
        """Serialize admission, input delivery and checkpoint handoff within one thread."""
        return self._locks.setdefault(thread_id, asyncio.Lock())

    async def history(self, thread_id: str) -> tuple[StateSnapshot, list[PendingInput]]:
        """Read the checkpoint and the remaining queue while the caller holds the thread lock."""
        snapshot = await self.graph.aget_state(graph_config(thread_id))
        queued = await self.threads.read_after(thread_id, snapshot.values.get("steer_offset", 0))
        return snapshot, queued

    def require_inactive(self, thread_id: str) -> None:
        if thread_id in self.active:
            raise ApiError(AgentErrorCode.RUN_ALREADY_ACTIVE, "此会话正在执行")

    def controlled_by(self, context: AgentRuntimeContext, window_id: UUID) -> ActiveRun | None:
        assert context.thread_id
        active = self.active.get(context.thread_id)
        if active and not active.initiated_by(context, window_id):
            raise ApiError(AgentErrorCode.RUN_ALREADY_ACTIVE, "只有发起窗口可以控制本次执行")
        return active

    def start(self, run: PreparedRun, window_id: UUID) -> MemoryObjectReceiveStream[BaseEvent]:
        thread_id = run.input.thread_id
        self.require_inactive(thread_id)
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
            active = self.controlled_by(context, window_id)
            if not active:
                snapshot = await self.graph.aget_state(graph_config(thread_id))
                if not snapshot.interrupts:
                    return False
                await close_incomplete_turn(self.graph, thread_id, snapshot=snapshot)
                return True
            state = active.context.run
            if not state.stopping:
                state.stopping = True
                state.accepting = False
                if state.in_model:
                    active.task.cancel()
        terminal = await asyncio.shield(active.task)
        if isinstance(terminal, RunErrorEvent) and terminal.code != str(
            AgentErrorCode.RUN_CANCELLED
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
                if state.stopping:
                    terminal = RunErrorEvent(
                        code=AgentErrorCode.RUN_CANCELLED, message="已停止本次会话执行"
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
    ) -> tuple[Terminal, StateSnapshot]:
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
                        state.accepting = False
                        continue
                    if isinstance(event, TextMessageContentEvent):
                        if event.message_id != message_id:
                            message_id = event.message_id
                            tokens.clear()
                        tokens.append(event.delta)
                    with suppress(BrokenResourceError):
                        sender.send_nowait(event)
        except asyncio.CancelledError:
            if not state.stopping:
                raise
        except Exception as exc:
            logger.warning(
                "Agent run failed trace_id=%s error_type=%s", context.trace_id, type(exc).__name__
            )
        state.accepting = False
        if terminal is None:
            terminal = RunErrorEvent(
                code=AgentErrorCode.AGENT_RUN_FAILED, message="会话执行失败，请重试"
            )
        snapshot = agent.final_state
        if state.stopping or isinstance(terminal, RunErrorEvent):
            partial = (
                AIMessage(
                    content="".join(tokens),
                    id=message_id,
                    response_metadata={"createdAt": datetime.now(UTC).isoformat()},
                )
                if tokens and isinstance(terminal, RunErrorEvent)
                else None
            )
            snapshot = await close_incomplete_turn(
                self.graph,
                thread_id,
                partial,
                failure=terminal.message
                if isinstance(terminal, RunErrorEvent) and not state.stopping
                else None,
                initial=state.initial,
                snapshot=snapshot,
            )
        return terminal, snapshot or await self.graph.aget_state(graph_config(thread_id))

    async def _finish(self, run: PreparedRun, snapshot: StateSnapshot) -> None:
        context = run.context
        thread_id = run.input.thread_id
        try:
            await self.threads.touch(context, snapshot.values.get("messages", []))
        except SQLAlchemyError as exc:
            logger.warning(
                "Thread index update failed trace_id=%s error_type=%s",
                context.trace_id,
                type(exc).__name__,
            )
        if self.on_finish:
            await self.on_finish(run)
        async with context.run.input_lock:
            if offset := snapshot.values.get("steer_offset"):
                try:
                    await self.threads.delete_through(thread_id, offset)
                except SQLAlchemyError as exc:
                    logger.warning(
                        "Pending input cleanup failed trace_id=%s error_type=%s",
                        context.trace_id,
                        type(exc).__name__,
                    )
            if context.run.stopping and snapshot.interrupts:
                await close_incomplete_turn(self.graph, thread_id, snapshot=snapshot)
