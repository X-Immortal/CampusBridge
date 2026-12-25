import asyncio
import logging
from collections.abc import AsyncGenerator
from contextlib import aclosing, suppress

from ag_ui.core import RunErrorEvent, RunFinishedEvent, RunFinishedSuccessOutcome, RunStartedEvent
from ag_ui.encoder import EventEncoder
from anyio import create_memory_object_stream
from anyio.abc import ObjectSendStream
from fastapi.responses import StreamingResponse
from langsmith import tracing_context
from sqlalchemy.exc import SQLAlchemyError
from starlette.types import Receive, Scope, Send

from campusbridge_agent.api.dependencies import AppServices
from campusbridge_agent.api.inputs import PreparedRun
from campusbridge_agent.errors import AgentErrorCode
from campusbridge_agent.ui.adapter import CampusUiAgent

logger = logging.getLogger(__name__)


async def produce_events(
    services: AppServices, run: PreparedRun, encoder: EventEncoder, outgoing: ObjectSendStream[str]
) -> None:
    input = run.input
    context = run.context
    callbacks = services.tracing.callbacks(context.trace_id, context.thread_id, context.user_id)
    agent = CampusUiAgent(
        services.graph,
        context,
        config={"callbacks": callbacks},
        internal_user_action=run.internal_user_action,
    )
    content = (
        input.messages[-1].content if input.messages and not run.internal_user_action else None
    )
    message = content if isinstance(content, str) else None

    try:
        with tracing_context(enabled=False):
            async for event in agent.events(input, run.snapshot):
                await outgoing.send(encoder.encode(event))
                if (
                    message is not None
                    and isinstance(event, RunFinishedEvent)
                    and event.outcome
                    and event.outcome.type == "success"
                ):
                    services.memories.schedule(context, message)
    except asyncio.CancelledError:
        raise
    except Exception as exc:
        logger.warning(
            "Agent response failed trace_id=%s error_type=%s",
            context.trace_id,
            type(exc).__name__,
        )
        await outgoing.send(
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
                await services.threads.touch(
                    context, preview, agent.final_state.values.get("active_draft_id")
                )
            except SQLAlchemyError as exc:
                logger.warning(
                    "Thread index update failed trace_id=%s error_type=%s",
                    context.trace_id,
                    type(exc).__name__,
                )


async def stream_events(
    services: AppServices, run: PreparedRun, accept: str
) -> AsyncGenerator[str]:
    input = run.input
    encoder = EventEncoder(accept)
    replay = run.replay
    if replay is not None:
        yield encoder.encode(RunStartedEvent(thread_id=input.thread_id, run_id=input.run_id))
        yield encoder.encode(
            RunFinishedEvent(
                thread_id=input.thread_id,
                run_id=input.run_id,
                result=replay,
                outcome=RunFinishedSuccessOutcome(),
            )
        )
        return

    outgoing, incoming = create_memory_object_stream[str](16)
    key = (run.context.user_id, input.thread_id, input.run_id)
    task = asyncio.create_task(produce_events(services, run, encoder, outgoing))
    # Cancellation can happen before the producer starts.
    task.add_done_callback(lambda _: outgoing.close())
    services.runs[key] = task
    try:
        async with incoming:
            async for event in incoming:
                yield event
        if task.cancelled():
            yield encoder.encode(
                RunErrorEvent(code=AgentErrorCode.RUN_CANCELLED, message="已取消本次会话执行")
            )
    finally:
        services.runs.pop(key, None)
        if not task.done():
            task.cancel()
        with suppress(asyncio.CancelledError):
            await task


class RunStreamResponse(StreamingResponse):
    media_type = "text/event-stream"

    def __init__(self, events: AsyncGenerator[str]) -> None:
        super().__init__(
            events,
            headers={"Cache-Control": "no-store", "X-Accel-Buffering": "no"},
        )
        self.events = events

    async def __call__(self, scope: Scope, receive: Receive, send: Send) -> None:
        async with aclosing(self.events):
            await super().__call__(scope, receive, send)
