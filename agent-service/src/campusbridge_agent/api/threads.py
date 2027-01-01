from typing import Annotated
from uuid import UUID

from fastapi import APIRouter, Header, Query, Request
from pydantic import StringConstraints

from campusbridge_agent.api.dependencies import LockedThread, Runtime, Services, ThreadRuntime
from campusbridge_agent.api.responses import ApiResponse, error_responses, reply
from campusbridge_agent.errors import AgentErrorCode, ApiError
from campusbridge_agent.schemas import ApiInput, PageResult
from campusbridge_agent.threads import ThreadView
from campusbridge_agent.ui.timeline import ThreadDetail, thread_detail

router = APIRouter(prefix="/threads", tags=["threads"])


ThreadTitle = Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=120)]


class CreateThread(ApiInput):
    title: ThreadTitle | None = None


class RenameThread(ApiInput):
    title: ThreadTitle


@router.post("")
async def create_thread(
    request: Request, services: Services, context: Runtime, body: CreateThread | None = None
) -> ApiResponse[ThreadView]:
    thread = await services.threads.create(context, body.title if body else None)
    return reply(request, thread)


@router.get("")
async def list_threads(
    request: Request,
    services: Services,
    context: Runtime,
    page: Annotated[int, Query(ge=1, le=100_000)] = 1,
    size: Annotated[int, Query(ge=1, le=100)] = 20,
) -> ApiResponse[PageResult[ThreadView]]:
    return reply(request, await services.threads.list_for_account(context, page, size))


@router.get("/{threadId}", response_model_exclude_unset=True, responses=error_responses(404))
async def get_thread(
    request: Request,
    services: Services,
    thread: LockedThread,
    context: ThreadRuntime,
    window_id: Annotated[UUID | None, Header(alias="X-Window-Id")] = None,
    before: str | None = None,
    limit: Annotated[int, Query(ge=1, le=100)] = 30,
) -> ApiResponse[ThreadDetail]:
    snapshot, queued, state, initiator = await services.runs.history(context, window_id)
    canvases = await services.canvases.list_for_thread(thread.thread_id)
    return reply(
        request,
        thread_detail(
            snapshot,
            thread,
            before,
            limit,
            services.business_tools,
            canvases,
            queued,
            state,
            initiator,
        ),
    )


@router.patch("/{threadId}", responses=error_responses(404))
async def rename_thread(
    request: Request, services: Services, context: ThreadRuntime, body: RenameThread
) -> ApiResponse[ThreadView]:
    thread = await services.threads.rename(context, body.title)
    if thread is None:
        raise ApiError(AgentErrorCode.RESOURCE_NOT_FOUND, "会话不存在")
    return reply(request, thread)


@router.delete("/{threadId}", responses=error_responses(404, 409))
async def archive_thread(
    request: Request, services: Services, context: ThreadRuntime, thread: LockedThread
) -> ApiResponse[None]:
    services.runs.require_inactive(thread.thread_id)
    if not await services.threads.archive(context):
        raise ApiError(AgentErrorCode.RESOURCE_NOT_FOUND, "会话不存在")
    return reply(request, None)
