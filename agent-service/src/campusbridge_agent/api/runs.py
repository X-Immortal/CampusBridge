from contextlib import asynccontextmanager
from dataclasses import replace
from datetime import UTC, datetime
from typing import Annotated

from fastapi import APIRouter, Depends, Path, Request
from fastapi.responses import StreamingResponse
from langchain_core.messages import HumanMessage

from campusbridge_agent.api.dependencies import OwnedThread, Services, ThreadRuntime
from campusbridge_agent.api.inputs import (
    SteerInput,
    StreamInput,
    prepare_input,
    thread_references,
    user_input,
)
from campusbridge_agent.api.responses import ApiResponse, reply
from campusbridge_agent.api.stream import RunStreamResponse, stream_events
from campusbridge_agent.api.thread_lock import exclusive_thread
from campusbridge_agent.errors import AgentErrorCode, ApiError
from campusbridge_agent.harness.control import finish_stopped_turn
from campusbridge_agent.harness.state import InterruptReason, graph_config
from campusbridge_agent.schemas import ApiModel, Identifier
from campusbridge_agent.ui.canvas import canvas_edits

router = APIRouter(prefix="/threads", tags=["runs"])


class CancelResult(ApiModel):
    run_id: str
    cancelled: bool


@router.post(
    "/{threadId}/runs/stream",
    dependencies=[Depends(exclusive_thread)],
    response_class=StreamingResponse,
    responses={200: {"content": {RunStreamResponse.media_type: {"schema": {"type": "string"}}}}},
)
async def run_stream(
    request: Request,
    services: Services,
    context: ThreadRuntime,
    thread: OwnedThread,
    body: StreamInput,
) -> StreamingResponse:
    if body.thread_id != thread.thread_id:
        raise ApiError(AgentErrorCode.VALIDATION_FAILED, "请求中的会话编号与路径不一致")
    if services.models.main_agent is None:
        raise ApiError(AgentErrorCode.SERVICE_UNAVAILABLE, "主模型尚未配置")
    context = replace(
        context, run_id=body.run_id, settings=await services.accounts.get(context.user_id)
    )
    snapshot = await services.graph.aget_state(graph_config(thread.thread_id))
    recorded = {message.id for message in snapshot.values.get("messages", [])}
    context.run.inbox = [m for m in thread.pending_inputs if m.id not in recorded]
    run = await prepare_input(services.approvals, body, context, snapshot)
    return RunStreamResponse(stream_events(services, run, request.headers.get("Accept", "")))


class SteerResult(ApiModel):
    run_id: str
    message_id: str


@router.post("/{threadId}/runs/{runId}/steer")
async def steer_run(
    request: Request,
    services: Services,
    context: ThreadRuntime,
    thread: OwnedThread,
    run_id: Annotated[Identifier, Path(alias="runId")],
    body: SteerInput,
) -> ApiResponse[SteerResult]:
    active = services.runs.get((context.user_id, thread.thread_id, run_id))
    if not active:
        raise ApiError(AgentErrorCode.RESOURCE_NOT_FOUND, "运行已结束，请在会话中发送新消息")
    run = active.context.run
    props = body.forwarded_props
    async with run.input_lock:
        if active.task.done() or not run.accepting or run.stopping:
            raise ApiError(AgentErrorCode.BUSINESS_CONFLICT, "运行已结束，请在会话中发送新消息")
        if props and (props.selection or props.a2ui_client_data_model):
            snapshot = await services.graph.aget_state(graph_config(thread.thread_id))
            context.run.refs = thread_references(snapshot, props.selection)
            context.run.canvas_edits = canvas_edits(
                snapshot.values.get("canvases", {}),
                props.a2ui_client_data_model,
                props.canvas_revisions,
                context.bearer_token,
            )
        context.run.questions = run.questions.copy()
        latest, metadata = user_input(body.messages[0] if body.messages else None, props, context)
        if context.run.canvas_edits:
            metadata["canvasEdits"] = [edit.model_dump() for edit in context.run.canvas_edits]
        assert isinstance(latest.content, str)
        message = HumanMessage(
            id=latest.id,
            content=latest.content,
            response_metadata={**metadata, "createdAt": datetime.now(UTC).isoformat()},
        )
        await services.threads.append_input(context, message)
        if question_id := metadata.get("questionId"):
            run.questions.pop(str(question_id), None)
        run.inbox.append(message)
    return reply(request, SteerResult(run_id=run_id, message_id=latest.id))


@router.post("/{threadId}/runs/{runId}/cancel")
async def cancel_run(
    request: Request,
    services: Services,
    context: ThreadRuntime,
    thread: OwnedThread,
    run_id: Annotated[Identifier, Path(alias="runId")],
) -> ApiResponse[CancelResult]:
    active = services.runs.get((context.user_id, thread.thread_id, run_id))
    if active and not active.task.done():
        state = active.context.run
        if not state.stopping:
            state.stopping = True
            if not state.write_started:
                active.task.cancel()
    else:
        async with asynccontextmanager(exclusive_thread)(services, context):
            snapshot = await services.graph.aget_state(graph_config(thread.thread_id))
            if not snapshot.interrupts or not all(
                item.value.get("type") == InterruptReason.ASK_USER
                and item.value.get("runId") == run_id
                for item in snapshot.interrupts
            ):
                raise ApiError(AgentErrorCode.RESOURCE_NOT_FOUND, "运行中的会话不存在")
            await finish_stopped_turn(services.graph, thread.thread_id)
    return reply(request, CancelResult(run_id=run_id, cancelled=True))
