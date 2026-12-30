from contextlib import asynccontextmanager
from dataclasses import replace
from typing import Annotated

from fastapi import APIRouter, Depends, Path, Request
from fastapi.responses import StreamingResponse
from langchain_core.messages import HumanMessage

from campusbridge_agent.api.dependencies import OwnedThread, Services, ThreadRuntime
from campusbridge_agent.api.inputs import (
    SteerInput,
    StreamInput,
    prepare_input,
    user_input,
)
from campusbridge_agent.api.responses import ApiResponse, reply
from campusbridge_agent.api.stream import RunStreamResponse, stream_events
from campusbridge_agent.api.thread_lock import exclusive_thread
from campusbridge_agent.errors import AgentErrorCode, ApiError
from campusbridge_agent.harness.control import close_incomplete_turn
from campusbridge_agent.harness.state import InterruptReason, graph_config
from campusbridge_agent.runtime import RunState
from campusbridge_agent.schemas import ApiModel, Identifier
from campusbridge_agent.ui.canvas import CanvasEdit, canvas_edits

router = APIRouter(prefix="/threads", tags=["runs"])


class CancelResult(ApiModel):
    run_id: str
    cancelled: bool


def enqueue_steer(run: RunState, message: HumanMessage) -> None:
    # Pending inputs from a stopped run precede the current request and any new Steer.
    run.canvas_edits.extend(
        CanvasEdit.model_validate(edit) for edit in message.response_metadata.pop("canvasEdits", [])
    )
    run.inbox.append(message)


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
    for message in thread.pending_inputs:
        if message.id not in recorded:
            enqueue_steer(context.run, message)
    run = prepare_input(body, context, snapshot)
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
        edits = []
        if props and props.a2ui_client_data_model:
            snapshot = await services.graph.aget_state(graph_config(thread.thread_id))
            edits = canvas_edits(
                snapshot.values.get("canvases", {}),
                props.a2ui_client_data_model,
                props.canvas_revisions,
            )
        context.run.questions = run.questions.copy()
        message = user_input(body.messages[0] if body.messages else None, props, context.run)
        assert message.id
        if edits:
            message.response_metadata["canvasEdits"] = [edit.model_dump() for edit in edits]
        await services.threads.append_input(context, message)
        if question_id := message.response_metadata.get("questionId"):
            run.questions.pop(str(question_id), None)
        enqueue_steer(run, message)
    return reply(request, SteerResult(run_id=run_id, message_id=message.id))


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
            await close_incomplete_turn(services.graph, thread.thread_id)
    return reply(request, CancelResult(run_id=run_id, cancelled=True))
