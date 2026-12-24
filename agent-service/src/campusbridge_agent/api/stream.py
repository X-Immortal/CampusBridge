import asyncio
import logging
from collections.abc import AsyncGenerator
from contextlib import aclosing, suppress
from dataclasses import dataclass

from ag_ui.core import RunAgentInput, RunErrorEvent, RunFinishedEvent, RunStartedEvent
from ag_ui.encoder import EventEncoder
from fastapi import Request
from fastapi.responses import StreamingResponse
from langgraph.types import StateSnapshot
from langsmith import tracing_context
from pydantic import JsonValue
from sqlalchemy.exc import SQLAlchemyError
from starlette.types import Receive, Scope, Send

from campusbridge_agent.errors import AgentErrorCode
from campusbridge_agent.runtime import AgentRuntimeContext
from campusbridge_agent.ui.adapter import CampusUiAgent

logger = logging.getLogger(__name__)


@dataclass(frozen=True)
class PreparedRun:
    input: RunAgentInput
    context: AgentRuntimeContext
    snapshot: StateSnapshot
    replay: dict[str, JsonValue] | None = None
    internal_user_action: bool = False


async def stream_events(request: Request, run: PreparedRun) -> AsyncGenerator[str]:
    state = request.app.state
    input = run.input
    context = run.context
    replay = run.replay
    encoder = EventEncoder(request.headers.get("Accept", ""))
    if replay is not None:
        yield encoder.encode(RunStartedEvent(thread_id=input.thread_id, run_id=input.run_id))
        yield encoder.encode(
            RunFinishedEvent.model_validate(
                {
                    "threadId": input.thread_id,
                    "runId": input.run_id,
                    "result": replay,
                    "outcome": {"type": "success"},
                }
            )
        )
        return

    callbacks = state.tracing.callbacks(context.trace_id, context.thread_id, context.user_id)
    agent = CampusUiAgent(
        state.graph,
        context,
        config={"callbacks": callbacks},
        internal_user_action=run.internal_user_action,
    )
    queue: asyncio.Queue[str | None] = asyncio.Queue(maxsize=16)
    key = (context.user_id, input.thread_id, input.run_id)

    content = (
        input.messages[-1].content if input.messages and not run.internal_user_action else None
    )
    message = content if isinstance(content, str) else None

    async def stream() -> None:
        try:
            with tracing_context(enabled=False):
                async for event in agent.events(input, run.snapshot):
                    await queue.put(encoder.encode(event))
                    if (
                        message is not None
                        and isinstance(event, RunFinishedEvent)
                        and event.outcome
                        and event.outcome.type == "success"
                    ):
                        state.memories.schedule(context, message)
        except asyncio.CancelledError:
            raise
        except Exception as exc:
            logger.warning(
                "Agent response failed trace_id=%s error_type=%s",
                context.trace_id,
                type(exc).__name__,
            )
            await queue.put(
                encoder.encode(
                    RunErrorEvent(
                        code=AgentErrorCode.AGENT_RUN_FAILED,
                        message="会话执行失败，请重试",
                    )
                )
            )
        else:
            if agent.final_state is not None:
                preview = message[:160] if message is not None else None
                try:
                    await state.threads.touch(
                        context, preview, agent.final_state.values.get("active_draft_id")
                    )
                except SQLAlchemyError as exc:
                    logger.warning(
                        "Thread index update failed trace_id=%s error_type=%s",
                        context.trace_id,
                        type(exc).__name__,
                    )
        finally:
            if (running := asyncio.current_task()) is not None and not running.cancelling():
                await queue.put(None)

    task = asyncio.create_task(stream())
    state.runs[key] = task
    try:
        while True:
            next_event = asyncio.create_task(queue.get())
            try:
                done, _ = await asyncio.wait(
                    (task, next_event), return_when=asyncio.FIRST_COMPLETED
                )
                if next_event not in done:
                    if task.cancelled():
                        yield encoder.encode(
                            RunErrorEvent(
                                code=AgentErrorCode.RUN_CANCELLED, message="已取消本次会话执行"
                            )
                        )
                    break
                event = next_event.result()
                if event is None:
                    break
                yield event
            finally:
                if not next_event.done():
                    next_event.cancel()
                    with suppress(asyncio.CancelledError):
                        await next_event
    finally:
        state.runs.pop(key, None)
        if not task.done():
            task.cancel()
        with suppress(asyncio.CancelledError):
            await task


class RunStreamResponse(StreamingResponse):
    def __init__(self, events: AsyncGenerator[str]) -> None:
        super().__init__(
            events,
            media_type="text/event-stream",
            headers={"Cache-Control": "no-store", "X-Accel-Buffering": "no"},
        )
        self.events = events

    async def __call__(self, scope: Scope, receive: Receive, send: Send) -> None:
        async with aclosing(self.events):
            await super().__call__(scope, receive, send)
