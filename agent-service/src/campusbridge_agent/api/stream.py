import asyncio
import logging
from collections.abc import AsyncGenerator
from contextlib import aclosing, suppress
from datetime import UTC, datetime

from ag_ui.core import (
    RunErrorEvent,
    RunFinishedEvent,
    RunFinishedSuccessOutcome,
    RunStartedEvent,
    TextMessageContentEvent,
)
from ag_ui.encoder import EventEncoder
from anyio import CancelScope, create_memory_object_stream
from anyio.abc import ObjectSendStream
from fastapi.responses import StreamingResponse
from langchain_core.messages import AIMessage
from langsmith import tracing_context
from sqlalchemy.exc import SQLAlchemyError
from starlette.types import Receive, Scope, Send

from campusbridge_agent.api.dependencies import ActiveRun, AppServices
from campusbridge_agent.api.inputs import PreparedRun
from campusbridge_agent.errors import AgentErrorCode
from campusbridge_agent.harness.control import close_incomplete_turn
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
    )
    texts = context.run.user_texts
    message_id = None
    tokens: list[str] = []
    failure = None

    try:
        with tracing_context(enabled=False):
            async for event in agent.events(input, run.snapshot):
                if context.run.stopping:
                    continue
                if isinstance(event, RunErrorEvent):
                    failure = event.message
                if isinstance(event, (RunFinishedEvent, RunErrorEvent)):
                    async with context.run.input_lock:
                        context.run.accepting = False
                if isinstance(event, TextMessageContentEvent):
                    if event.message_id != message_id:
                        message_id = event.message_id
                        tokens.clear()
                    tokens.append(event.delta)
                await outgoing.send(encoder.encode(event))
                if texts and isinstance(event, RunFinishedEvent):
                    services.memories.schedule(context, "\n".join(texts))
    except asyncio.CancelledError:
        context.run.stopping = True
        raise
    except Exception as exc:
        failure = "会话执行失败，请重试"
        logger.warning(
            "Agent response failed trace_id=%s error_type=%s",
            context.trace_id,
            type(exc).__name__,
        )
        await outgoing.send(
            encoder.encode(
                RunErrorEvent(
                    code=AgentErrorCode.AGENT_RUN_FAILED,
                    message=failure,
                )
            )
        )
    finally:
        if context.run.stopping or failure:
            async with context.run.input_lock:
                context.run.accepting = False
                partial = (
                    AIMessage(
                        content="".join(tokens),
                        id=message_id,
                        response_metadata={"createdAt": datetime.now(UTC).isoformat()},
                    )
                    if tokens
                    else None
                )
                agent.final_state = await close_incomplete_turn(
                    services.graph, input.thread_id, partial, failure=failure
                )
        if agent.final_state is not None:
            context.run.acknowledge(agent.final_state.values.get("messages", []))
            preview = texts[-1][:160] if texts else None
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
    services.runs[key] = ActiveRun(run.context, task)
    try:
        async with incoming:
            async for event in incoming:
                yield event
        if task.cancelled() or run.context.run.stopping:
            yield encoder.encode(
                RunErrorEvent(code=AgentErrorCode.RUN_CANCELLED, message="已取消本次会话执行")
            )
    finally:
        services.runs.pop(key, None)
        state = run.context.run
        if not task.done() and not state.stopping:
            state.stopping = True
            if not state.write_started:
                task.cancel()
        # Starlette cancels the SSE reader on disconnect. A second cancellation
        # here would interrupt the producer's write or its final checkpoint.
        with CancelScope(shield=True), suppress(asyncio.CancelledError):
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
