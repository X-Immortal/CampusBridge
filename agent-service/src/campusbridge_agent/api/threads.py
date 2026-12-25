from typing import Annotated

from fastapi import APIRouter, Depends, Query, Request
from pydantic import Field

from campusbridge_agent.api.dependencies import OwnedThread, Runtime, Services, ThreadRuntime
from campusbridge_agent.api.responses import ApiResponse, reply
from campusbridge_agent.api.thread_lock import exclusive_thread
from campusbridge_agent.clients.drafts import load_draft
from campusbridge_agent.errors import AgentErrorCode, ApiError
from campusbridge_agent.harness.state import graph_config
from campusbridge_agent.memory.threads import ThreadView
from campusbridge_agent.schemas import ApiInput, PageResult, ThreadReferences
from campusbridge_agent.tools.state import reference_updates
from campusbridge_agent.ui.timeline import ThreadDetail, thread_detail

router = APIRouter(prefix="/threads", tags=["threads"])


class CreateThread(ThreadReferences, ApiInput):
    title: str | None = Field(default=None, min_length=1, max_length=120)


@router.post("")
async def create_thread(
    request: Request, services: Services, context: Runtime, body: CreateThread | None = None
) -> ApiResponse[ThreadView]:
    draft_id = body.draft_id if body else None
    updates = reference_updates(body, from_native=True) if body else {}
    if body and draft_id is not None:
        draft = await load_draft(services.business, context, draft_id)
        updates["active_draft_version"] = body.draft_version or draft.draft_version
    async with services.threads.create(context, body.title if body else None, draft_id) as thread:
        if updates:
            await services.graph.aupdate_state(
                graph_config(thread.thread_id), updates, as_node="__start__"
            )
    return reply(request, thread)


@router.get("")
async def list_threads(
    request: Request,
    services: Services,
    context: Runtime,
    page: Annotated[int, Query(ge=1, le=100_000)] = 1,
    size: Annotated[int, Query(ge=1, le=100)] = 20,
) -> ApiResponse[PageResult[ThreadView]]:
    return reply(request, await services.threads.list(context, page, size))


@router.get("/{threadId}", response_model_exclude_unset=True)
async def get_thread(
    request: Request,
    services: Services,
    thread: OwnedThread,
    before: str | None = None,
    limit: Annotated[int, Query(ge=1, le=100)] = 30,
) -> ApiResponse[ThreadDetail]:
    snapshot = await services.graph.aget_state(graph_config(thread.thread_id))
    return reply(request, thread_detail(snapshot, thread, before, limit))


@router.delete("/{threadId}", dependencies=[Depends(exclusive_thread)])
async def archive_thread(
    request: Request, services: Services, context: ThreadRuntime
) -> ApiResponse[None]:
    if not await services.threads.archive(context):
        raise ApiError(AgentErrorCode.RESOURCE_NOT_FOUND, "会话不存在")
    return reply(request, None)
