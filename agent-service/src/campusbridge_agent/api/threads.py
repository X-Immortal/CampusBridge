from dataclasses import replace
from typing import Annotated, Any

from fastapi import APIRouter, Depends, Query, Request
from fastapi.responses import JSONResponse
from langchain_core.messages import AIMessage, HumanMessage, ToolMessage
from langchain_core.runnables import RunnableConfig
from langgraph.types import Interrupt, StateSnapshot
from pydantic import Field
from starlette.datastructures import State

from campusbridge_agent.api.contracts import ApiInput
from campusbridge_agent.api.dependencies import OwnedThread, Runtime
from campusbridge_agent.api.responses import reply
from campusbridge_agent.api.thread_lock import exclusive_thread
from campusbridge_agent.auth import AgentRuntimeContext
from campusbridge_agent.errors import AgentErrorCode, ApiError
from campusbridge_agent.harness.state import ApprovalDetail, TaskContextView
from campusbridge_agent.memory.draft_sync import (
    DraftFields,
    DraftSyncError,
    TaskDraftState,
    current_draft,
    draft_state_update,
)
from campusbridge_agent.tools.tasks import PositiveId
from campusbridge_agent.ui.surfaces import DRAFT_SURFACE_ID, approval_operations, draft_operations

router = APIRouter(prefix="/threads", tags=["threads"])


class CreateThread(ApiInput):
    title: str | None = Field(default=None, min_length=1, max_length=120)
    draft_id: PositiveId | None = None
    task_id: PositiveId | None = None


class DraftPatch(ApiInput):
    fields: DraftFields
    client_state_version: int = Field(ge=0, strict=True)


def graph_config(thread_id: str) -> RunnableConfig:
    return {"configurable": {"thread_id": thread_id}}


def open_interrupts(snapshot: StateSnapshot) -> list[Interrupt]:
    return [item for task in snapshot.tasks for item in task.interrupts]


@router.post("")
async def create_thread(
    request: Request, context: Runtime, body: CreateThread | None = None
) -> JSONResponse:
    state = request.app.state
    draft = (
        await state.drafts.load(context, body.draft_id, 1)
        if body and body.draft_id is not None
        else None
    )
    thread = await state.threads.create(context, body.title if body else None)
    context = replace(context, thread_id=thread.thread_id)
    updates: dict[str, Any] = {}
    if body and body.task_id:
        updates["active_task_context"] = {"task_id": body.task_id}
    operations = []
    if draft:
        updates.update(draft_state_update(draft))
        operations = draft_operations(draft.wire(), new=True)
        await state.drafts.update_catalog(context, draft)
        thread = thread.model_copy(update={"active_draft_id": draft.draft_id})
    if updates:
        await state.graph.aupdate_state(
            graph_config(thread.thread_id), updates, as_node="__start__"
        )
    return reply(
        request,
        {
            **thread.model_dump(mode="json", by_alias=True),
            "activeDraft": draft.wire() if draft else None,
            "stateVersion": 1 if draft else 0,
            "a2uiOperations": operations,
        },
    )


@router.get("")
async def list_threads(
    request: Request,
    context: Runtime,
    page: Annotated[int, Query(ge=1, le=100_000)] = 1,
    size: Annotated[int, Query(ge=1, le=100)] = 20,
) -> JSONResponse:
    return reply(request, await request.app.state.threads.list(context, page, size))


@router.get("/{threadId}")
async def get_thread(request: Request, thread: OwnedThread) -> JSONResponse:
    snapshot = await request.app.state.graph.aget_state(graph_config(thread.thread_id))
    state = snapshot.values
    pending = state.get("pending_approval")
    active = state.get("active_draft")
    surfaces = dict(state.get("ui_surfaces", {}))
    if active:
        surfaces[DRAFT_SURFACE_ID] = draft_operations(active, new=True)
    if pending and (interrupts := open_interrupts(snapshot)):
        surface_id, operations = approval_operations(pending, interrupts[0].id)
        surfaces[surface_id] = operations
    return reply(
        request,
        {
            **thread.model_dump(mode="json", by_alias=True),
            "messages": [
                {
                    "id": message.id,
                    "role": "user" if isinstance(message, HumanMessage) else "assistant",
                    "content": message.content,
                }
                for message in state.get("messages", [])[-24:]
                if isinstance(message, (HumanMessage, AIMessage)) and message.content
            ],
            "activeDraft": active,
            "stateVersion": state.get("state_version", 0),
            "activeTaskContext": TaskContextView.model_validate(task_context).model_dump(
                by_alias=True, exclude_unset=True
            )
            if (task_context := state.get("active_task_context"))
            else None,
            "uiSurfaces": surfaces,
            "pendingApproval": ApprovalDetail.model_validate(pending) if pending else None,
        },
    )


@router.delete("/{threadId}", dependencies=[Depends(exclusive_thread)])
async def archive_thread(request: Request, context: Runtime) -> JSONResponse:
    if not await request.app.state.threads.archive(context):
        raise ApiError(AgentErrorCode.RESOURCE_NOT_FOUND, "会话不存在")
    return reply(request)


async def save_draft_state(
    state: State,
    context: AgentRuntimeContext,
    config: RunnableConfig,
    snapshot: StateSnapshot,
    draft: TaskDraftState,
) -> None:
    updates = draft_state_update(draft)
    if open_interrupts(snapshot):
        # Complete dangling tool calls before resetting the old continuation.
        messages = snapshot.values.get("messages", [])
        answered = {
            message.tool_call_id for message in messages if isinstance(message, ToolMessage)
        }
        latest = next((msg for msg in reversed(messages) if isinstance(msg, AIMessage)), None)
        if latest:
            updates["messages"] = [
                ToolMessage("草稿已更新，请根据当前版本重新决策。", tool_call_id=call["id"])
                for call in latest.tool_calls
                if call["id"] is not None and call["id"] not in answered
            ]
    await state.graph.aupdate_state(config, updates, as_node="__start__")
    await state.drafts.update_catalog(context, draft)


@router.put("/{threadId}/draft", dependencies=[Depends(exclusive_thread)])
async def update_draft(
    request: Request, context: Runtime, thread: OwnedThread, body: DraftPatch
) -> JSONResponse:
    state = request.app.state
    config = graph_config(thread.thread_id)
    snapshot = await state.graph.aget_state(config)
    version = snapshot.values.get("state_version", 0)
    if body.client_state_version != version:
        raise ApiError(AgentErrorCode.DRAFT_VERSION_CONFLICT, "草稿已有更新，请重新加载")
    current = current_draft(snapshot.values)
    try:
        draft = await state.drafts.sync(context, current, body.fields, version)
    except DraftSyncError as exc:
        if exc.draft:
            await save_draft_state(state, context, config, snapshot, exc.draft)
        raise
    await save_draft_state(state, context, config, snapshot, draft)
    return reply(
        request,
        {
            "draft": draft.wire(),
            "a2uiOperations": draft_operations(draft.wire()),
            "message": None if draft.persisted else "通过校园实名认证后可同步草稿箱",
        },
    )
