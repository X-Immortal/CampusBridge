from dataclasses import replace
from typing import Annotated

from ag_ui.core import RunAgentInput
from fastapi import APIRouter, Depends, Path, Request
from fastapi.responses import StreamingResponse
from pydantic import StringConstraints

from campusbridge_agent.api.dependencies import OwnedThread, Services, ThreadRuntime
from campusbridge_agent.api.inputs import prepare_input
from campusbridge_agent.api.responses import ApiResponse, reply
from campusbridge_agent.api.stream import RunStreamResponse, stream_events
from campusbridge_agent.api.thread_lock import exclusive_thread
from campusbridge_agent.errors import AgentErrorCode, ApiError
from campusbridge_agent.harness.state import graph_config
from campusbridge_agent.schemas import ApiModel

router = APIRouter(prefix="/threads", tags=["runs"])
RunId = Annotated[str, StringConstraints(pattern=r"^[A-Za-z0-9_-]{1,80}$")]


class StreamInput(RunAgentInput):
    run_id: RunId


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
    context = replace(context, run_id=body.run_id)
    snapshot = await services.graph.aget_state(graph_config(thread.thread_id))
    run = await prepare_input(services.approvals, body, context, snapshot)
    return RunStreamResponse(stream_events(services, run, request.headers.get("Accept", "")))


@router.post("/{threadId}/runs/{runId}/cancel")
async def cancel_run(
    request: Request,
    services: Services,
    context: ThreadRuntime,
    thread: OwnedThread,
    run_id: Annotated[RunId, Path(alias="runId")],
) -> ApiResponse[CancelResult]:
    task = services.runs.get((context.user_id, thread.thread_id, run_id))
    if not task or task.done():
        raise ApiError(AgentErrorCode.RESOURCE_NOT_FOUND, "运行中的会话不存在")
    task.cancel()
    return reply(request, CancelResult(run_id=run_id, cancelled=True))
