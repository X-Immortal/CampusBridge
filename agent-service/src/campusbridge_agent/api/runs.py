from typing import Annotated
from uuid import UUID

from fastapi import APIRouter, Header, Request
from fastapi.responses import StreamingResponse

from campusbridge_agent.api.dependencies import LockedThread, OwnedThread, Services, ThreadRuntime
from campusbridge_agent.api.inputs import SteerInput, StreamInput, prepare_input, user_input
from campusbridge_agent.api.responses import ApiResponse, reply
from campusbridge_agent.api.stream import RunStreamResponse
from campusbridge_agent.errors import AgentErrorCode, ApiError
from campusbridge_agent.harness.state import graph_config
from campusbridge_agent.schemas import ApiModel

router = APIRouter(prefix="/threads", tags=["runs"])
WindowId = Annotated[UUID, Header(alias="X-Window-Id")]


class StopResult(ApiModel):
    cancelled: bool


@router.post(
    "/{threadId}/runs/stream",
    response_class=StreamingResponse,
    responses={200: {"content": {RunStreamResponse.media_type: {"schema": {"type": "string"}}}}},
)
async def run_stream(
    request: Request,
    services: Services,
    context: ThreadRuntime,
    thread: LockedThread,
    window_id: WindowId,
    body: StreamInput,
) -> StreamingResponse:
    if body.thread_id != thread.thread_id:
        raise ApiError(AgentErrorCode.VALIDATION_FAILED, "请求中的会话编号与路径不一致")
    if services.models.main_agent is None:
        raise ApiError(AgentErrorCode.SERVICE_UNAVAILABLE, "主模型尚未配置")
    services.runs.require_idle(thread.thread_id)
    snapshot = await services.graph.aget_state(graph_config(thread.thread_id))
    queued = await services.threads.read_after(
        thread.thread_id, snapshot.values.get("steer_offset", 0)
    )
    context.run.surface_ids = await services.canvases.surface_ids(thread.thread_id)
    run = prepare_input(body, context, snapshot, queued)
    events = services.runs.start(run, window_id)
    return RunStreamResponse(events, request.headers.get("Accept", ""))


class SteerResult(ApiModel):
    message_id: str


@router.post("/{threadId}/steer")
async def steer_run(
    request: Request,
    services: Services,
    context: ThreadRuntime,
    thread: LockedThread,
    window_id: WindowId,
    body: SteerInput,
) -> ApiResponse[SteerResult]:
    active = services.runs.controlled_by(context, window_id)
    if not active:
        snapshot = await services.graph.aget_state(graph_config(thread.thread_id))
        if snapshot.interrupts:
            raise ApiError(
                AgentErrorCode.INTERRUPT_PENDING, "请先处理待答问题和工具确认，或停止本次运行"
            )
    if not active or not active.context.run.accepting:
        raise ApiError(AgentErrorCode.BUSINESS_CONFLICT, "当前执行已停止接收追加输入")
    run = active.context.run
    context.run.questions = run.questions.copy()
    message = user_input(
        body.messages[0] if body.messages else None, body.forwarded_props, context, steer=True
    )
    assert message.id
    await services.threads.append(thread.thread_id, message)
    if question_id := message.response_metadata.get("questionId"):
        run.questions.pop(str(question_id), None)
    return reply(request, SteerResult(message_id=message.id))


@router.post("/{threadId}/stop")
async def stop_thread(
    request: Request,
    services: Services,
    context: ThreadRuntime,
    thread: OwnedThread,
    window_id: WindowId,
) -> ApiResponse[StopResult]:
    cancelled = await services.runs.stop(context, window_id)
    return reply(request, StopResult(cancelled=cancelled))
