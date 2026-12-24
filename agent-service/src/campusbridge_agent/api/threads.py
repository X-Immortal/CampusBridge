from typing import Annotated, Any

from fastapi import APIRouter, Query, Request
from fastapi.responses import JSONResponse
from langchain_core.runnables import RunnableConfig
from langgraph.types import Interrupt, StateSnapshot
from pydantic import Field

from campusbridge_agent.api.dependencies import OwnedThread, Runtime
from campusbridge_agent.api.responses import reply
from campusbridge_agent.api.thread_lock import acquire_thread
from campusbridge_agent.clients.drafts import load_draft
from campusbridge_agent.errors import AgentErrorCode, ApiError
from campusbridge_agent.schemas import ApiInput, PositiveId
from campusbridge_agent.ui.timeline import thread_timeline

router = APIRouter(prefix="/threads", tags=["threads"])


class CreateThread(ApiInput):
    title: str | None = Field(default=None, min_length=1, max_length=120)
    draft_id: PositiveId | None = None
    task_id: PositiveId | None = None
    draft_version: PositiveId | None = None
    terms_version: PositiveId | None = None
    proof_id: PositiveId | None = None


def graph_config(thread_id: str) -> RunnableConfig:
    return {"configurable": {"thread_id": thread_id}}


def open_interrupts(snapshot: StateSnapshot) -> list[Interrupt]:
    return [item for task in snapshot.tasks for item in task.interrupts]


@router.post("")
async def create_thread(
    request: Request, context: Runtime, body: CreateThread | None = None
) -> JSONResponse:
    state = request.app.state
    draft_id = body.draft_id if body else None
    updates: dict[str, Any] = {}
    if body and draft_id is not None:
        draft = await load_draft(state.business, context, draft_id)
        updates["active_draft_id"] = draft_id
        updates["active_draft_version"] = body.draft_version or draft.draft_version
    if body and body.task_id:
        task = body.model_dump(include={"task_id", "terms_version", "proof_id"}, exclude_none=True)
        if body.proof_id:
            task["native_proof_id"] = body.proof_id
        updates["active_task_context"] = task
    thread = await state.threads.create(context, body.title if body else None, draft_id)
    if updates:
        await state.graph.aupdate_state(
            graph_config(thread.thread_id), updates, as_node="__start__"
        )
    return reply(request, thread)


@router.get("")
async def list_threads(
    request: Request,
    context: Runtime,
    page: Annotated[int, Query(ge=1, le=100_000)] = 1,
    size: Annotated[int, Query(ge=1, le=100)] = 20,
) -> JSONResponse:
    return reply(request, await request.app.state.threads.list(context, page, size))


@router.get("/{threadId}")
async def get_thread(
    request: Request,
    thread: OwnedThread,
    before: str | None = None,
    limit: Annotated[int, Query(ge=1, le=100)] = 30,
) -> JSONResponse:
    snapshot = await request.app.state.graph.aget_state(graph_config(thread.thread_id))
    return reply(
        request,
        {
            **thread.model_dump(mode="json", by_alias=True),
            **thread_timeline(snapshot, thread.created_at, before, limit),
        },
    )


@router.delete("/{threadId}")
async def archive_thread(request: Request, context: Runtime, thread: OwnedThread) -> JSONResponse:
    active = request.app.state.active_threads
    acquire_thread(active, thread.thread_id)
    try:
        if not await request.app.state.threads.archive(context):
            raise ApiError(AgentErrorCode.RESOURCE_NOT_FOUND, "会话不存在")
        return reply(request)
    finally:
        active.discard(thread.thread_id)
