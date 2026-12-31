from typing import Annotated
from uuid import UUID

from fastapi import APIRouter, Header, Request
from fastapi.responses import StreamingResponse

from campusbridge_agent.api.dependencies import LockedThread, OwnedThread, Services, ThreadRuntime
from campusbridge_agent.api.responses import ApiResponse, error_responses, reply
from campusbridge_agent.api.stream import RunStreamResponse
from campusbridge_agent.errors import AgentErrorCode, ApiError
from campusbridge_agent.harness.inputs import SteerInput, StreamInput
from campusbridge_agent.schemas import ApiModel

router = APIRouter(prefix="/threads", tags=["runs"])
WindowId = Annotated[UUID, Header(alias="X-Window-Id")]


class StopResult(ApiModel):
    cancelled: bool


@router.post(
    "/{threadId}/runs/stream",
    response_class=StreamingResponse,
    responses={
        **error_responses(503),
        200: {"content": {RunStreamResponse.media_type: {"schema": {"type": "string"}}}},
    },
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
    events = await services.runs.start(body, context, window_id)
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
    message_id = await services.runs.steer(body, context, window_id)
    return reply(request, SteerResult(message_id=message_id))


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
