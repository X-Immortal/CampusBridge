import re
from dataclasses import replace

from ag_ui.core import RunAgentInput
from fastapi import APIRouter, Depends, Request
from fastapi.responses import StreamingResponse

from campusbridge_agent.api.dependencies import OwnedThread, Runtime, Services
from campusbridge_agent.api.inputs import prepare_input
from campusbridge_agent.api.responses import ApiResponse, reply
from campusbridge_agent.api.stream import RunStreamResponse, stream_events
from campusbridge_agent.api.thread_lock import exclusive_thread
from campusbridge_agent.errors import AgentErrorCode, ApiError
from campusbridge_agent.harness.state import graph_config
from campusbridge_agent.schemas import ApiModel

router = APIRouter(prefix="/threads", tags=["runs"])
RUN_ID = re.compile(r"^[A-Za-z0-9_-]{1,80}$")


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
    request: Request, services: Services, context: Runtime, thread: OwnedThread, body: RunAgentInput
) -> StreamingResponse:
    if body.thread_id != thread.thread_id or not RUN_ID.fullmatch(body.run_id):
        raise ApiError(AgentErrorCode.VALIDATION_FAILED, "会话路径或运行标识无效")
    if services.models.main_agent is None:
        raise ApiError(AgentErrorCode.SERVICE_UNAVAILABLE, "主模型尚未配置")
    context = replace(context, run_id=body.run_id)
    snapshot = await services.graph.aget_state(graph_config(thread.thread_id))
    run = await prepare_input(services.approvals, body, context, snapshot)
    return RunStreamResponse(stream_events(services, run, request.headers.get("Accept", "")))


@router.post("/{threadId}/runs/{runId}/cancel")
async def cancel_run(
    request: Request, services: Services, context: Runtime, thread: OwnedThread, runId: str
) -> ApiResponse[CancelResult]:
    task = services.runs.get((context.user_id, thread.thread_id, runId))
    if not task or task.done():
        raise ApiError(AgentErrorCode.RESOURCE_NOT_FOUND, "运行中的会话不存在")
    task.cancel()
    return reply(request, CancelResult(run_id=runId, cancelled=True))
