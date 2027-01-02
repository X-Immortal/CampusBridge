from typing import Annotated, Self
from uuid import UUID

from fastapi import APIRouter, Header, Query, Request
from pydantic import Field, StrictBool, StringConstraints, model_validator

from campusbridge_agent.api.dependencies import LockedThread, Runtime, Services, ThreadRuntime
from campusbridge_agent.api.responses import ApiResponse, error_responses, reply
from campusbridge_agent.errors import AgentErrorCode, ApiError
from campusbridge_agent.harness.state import ExecutionState, can_continue, snapshot_messages
from campusbridge_agent.messages import QuestionCard, interrupt_value, turn_start
from campusbridge_agent.schemas import ApiInput, PageResult
from campusbridge_agent.surfaces.service import Canvas, CanvasEntry
from campusbridge_agent.threads import ThreadView
from campusbridge_agent.ui.interrupts import PendingInterrupt, describe_interrupt
from campusbridge_agent.ui.timeline import TimelinePage, timeline_page

router = APIRouter(prefix="/threads", tags=["threads"])


ThreadTitle = Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=120)]


class CreateThread(ApiInput):
    title: ThreadTitle | None = None
    confirm_important_actions: StrictBool = True


class UpdateThread(ApiInput):
    title: ThreadTitle | None = None
    confirm_important_actions: StrictBool | None = None

    @model_validator(mode="after")
    def check_change(self) -> Self:
        if self.title is None and self.confirm_important_actions is None:
            raise ValueError("请提供会话标题或操作确认方式")
        return self


class ThreadDetail(ThreadView, TimelinePage):
    execution_state: ExecutionState
    turn_started_at: str | None = Field(default=None, exclude_if=lambda value: value is None)
    is_initiator: bool
    can_continue: bool
    pending_interrupts: list[PendingInterrupt]
    canvases: list[CanvasEntry]
    active_canvas: Canvas | None


@router.post("")
async def create_thread(
    request: Request, services: Services, context: Runtime, body: CreateThread | None = None
) -> ApiResponse[ThreadView]:
    body = body or CreateThread()
    thread = await services.threads.create(context, body.title, body.confirm_important_actions)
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
) -> ApiResponse[ThreadDetail | TimelinePage]:
    snapshot, queued, state, initiator = await services.runs.history(context, window_id)
    messages = snapshot_messages(snapshot)
    if queued:
        messages = [*messages, *(row.message for row in queued)]
    pending: list[PendingInterrupt] = []
    cards: dict[str, QuestionCard] = {}
    if state == ExecutionState.WAITING:
        for raw in snapshot.interrupts:
            value = interrupt_value(raw)
            info = describe_interrupt(raw.id, value)
            pending.append(info)
            if info.question:
                cards[value["tool_call_id"]] = info.question
    page = await timeline_page(messages, cards, thread.thread_id, before, limit, services.surfaces)
    if before is not None:
        return reply(request, page)

    started_at = None
    if state != ExecutionState.IDLE:
        started_at = next((start for m in reversed(messages) if (start := turn_start(m))), None)
    entries, active = await services.surfaces.canvas_directory(thread.thread_id)
    return reply(
        request,
        ThreadDetail(
            **dict(thread),
            **dict(page),
            execution_state=state,
            turn_started_at=started_at,
            is_initiator=initiator,
            can_continue=state == ExecutionState.IDLE
            and can_continue(snapshot, has_queued_input=bool(queued)),
            pending_interrupts=pending,
            canvases=entries,
            active_canvas=active,
        ),
    )


@router.patch("/{threadId}", responses=error_responses(404))
async def update_thread(
    request: Request, services: Services, context: ThreadRuntime, body: UpdateThread
) -> ApiResponse[ThreadView]:
    thread = await services.threads.update(
        context, title=body.title, confirm_important_actions=body.confirm_important_actions
    )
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
