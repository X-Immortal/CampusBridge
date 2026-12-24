import asyncio
import json
import logging
import re
from collections.abc import AsyncGenerator
from contextlib import ExitStack, aclosing, suppress
from dataclasses import replace
from typing import Annotated, Any
from uuid import uuid4

from ag_ui.core import (
    ResumeEntry,
    RunAgentInput,
    RunErrorEvent,
    RunFinishedEvent,
    RunStartedEvent,
    UserMessage,
)
from ag_ui.encoder import EventEncoder
from fastapi import APIRouter, Request
from fastapi.responses import JSONResponse, StreamingResponse
from langchain_core.messages import AIMessage
from langgraph.types import Command, StateSnapshot
from langsmith import tracing_context
from pydantic import Field, JsonValue, ValidationError
from sqlalchemy.exc import SQLAlchemyError
from starlette.datastructures import State
from starlette.types import Receive, Scope, Send

from campusbridge_agent.api.dependencies import OwnedThread, Runtime
from campusbridge_agent.api.responses import reply
from campusbridge_agent.api.thread_lock import acquire_thread
from campusbridge_agent.api.threads import graph_config, open_interrupts
from campusbridge_agent.auth import AgentRuntimeContext
from campusbridge_agent.auth.privacy import strip_credentials
from campusbridge_agent.clients.business_api import BusinessApiError
from campusbridge_agent.clients.drafts import draft_lock, editable_fields, load_draft
from campusbridge_agent.errors import UNCERTAIN_WRITE_NOTICE, AgentErrorCode, ApiError
from campusbridge_agent.harness.approval import param_digest
from campusbridge_agent.harness.state import ApprovalDecision
from campusbridge_agent.memory.schema import ExecutionStatus
from campusbridge_agent.schemas import ApiInput, PendingApproval, ThreadReferences, ViewedRecords
from campusbridge_agent.ui.adapter import CampusUiAgent

router = APIRouter(prefix="/threads", tags=["runs"])
logger = logging.getLogger(__name__)
RUN_ID = re.compile(r"^[A-Za-z0-9_-]{1,80}$")


class Decision(ApiInput):
    type: ApprovalDecision


class ApprovalReply(ApiInput):
    approval_id: str = Field(min_length=1, max_length=64)
    decisions: Annotated[list[Decision], Field(min_length=1, max_length=1)]


class UserAction(ApiInput):
    name: str = Field(min_length=1, max_length=80)
    surface_id: str = Field(min_length=1, max_length=80)
    source_component_id: str = Field(min_length=1, max_length=80)
    context: dict[str, JsonValue] = Field(default_factory=dict)


def stale() -> ApiError:
    return ApiError(AgentErrorCode.APPROVAL_STALE, "审批对应的会话状态已变更，请重新发起审批")


def read_user_message(body: RunAgentInput, token: str) -> UserMessage | None:
    if not body.messages or body.messages[-1].role != "user":
        return None
    last = body.messages[-1]
    if not isinstance(last.content, str) or not last.content.strip() or len(last.content) > 8_000:
        raise ApiError(AgentErrorCode.VALIDATION_FAILED, "消息须为 1 至 8000 字的文本")
    return UserMessage(id=f"user_{uuid4().hex}", content=strip_credentials(last.content, token))


async def prepare_resume(
    state: State, resume: list[ResumeEntry], context: AgentRuntimeContext, snapshot: StateSnapshot
) -> tuple[list[ResumeEntry], AgentRuntimeContext, Any]:
    if len(resume) != 1:
        raise ApiError(AgentErrorCode.VALIDATION_FAILED, "每次恢复只接受一条中断回复")
    entry = resume[0]
    pending: PendingApproval | None = snapshot.values.get("pending_approval")
    interrupts = open_interrupts(snapshot)
    raw = next((item for item in interrupts if item.id == entry.interrupt_id), None)
    if raw and raw.value.get("type") == "ask_user" and pending is None:
        payload = None if entry.status == "cancelled" else entry.payload
        encoded = json.dumps(payload, ensure_ascii=False)
        if len(encoded) > 8_000:
            raise ApiError(AgentErrorCode.VALIDATION_FAILED, "表单回复过长")
        return (
            [
                entry.model_copy(
                    update={
                        "status": "resolved",
                        "payload": json.loads(strip_credentials(encoded, context.bearer_token)),
                    }
                )
            ],
            context,
            None,
        )
    try:
        answer = ApprovalReply.model_validate(entry.payload)
    except ValidationError as exc:
        raise ApiError(AgentErrorCode.VALIDATION_FAILED, "审批仅接受 approve 或 reject") from exc
    if not pending or pending["approval_id"] != answer.approval_id or raw is None:
        saved = await state.executions.get(context, answer.approval_id)
        if (
            saved
            and saved["status"] == ExecutionStatus.SUCCEEDED
            and entry.status == "resolved"
            and answer.decisions[0].type == ApprovalDecision.APPROVE
        ):
            return [], context, saved["result_summary"]["result"]
        if saved and saved["status"] == ExecutionStatus.PENDING:
            raise ApiError(AgentErrorCode.WRITE_ALREADY_ATTEMPTED, UNCERTAIN_WRITE_NOTICE)
        raise stale()
    last_ai = next(
        (
            message
            for message in reversed(snapshot.values.get("messages", []))
            if isinstance(message, AIMessage)
        ),
        None,
    )
    call = (
        next((item for item in last_ai.tool_calls if item["id"] == pending["tool_call_id"]), None)
        if last_ai
        else None
    )
    if (
        not call
        or call["name"] != pending["action_name"]
        or param_digest(call["args"], pending["locked_params"]) != pending["param_digest"]
    ):
        raise stale()
    decision = ApprovalDecision.REJECT if entry.status == "cancelled" else answer.decisions[0].type
    retry_count = raw.value.get("retryCount", 0)
    logger.info(
        "Approval decision trace_id=%s action=%s decision=%s",
        context.trace_id,
        pending["action_name"],
        decision,
    )
    context = replace(context, approved_id=pending["approval_id"], write_retry_count=retry_count)
    if decision == ApprovalDecision.APPROVE and pending["action_name"] in {
        "publish_task",
        "delete_task_draft",
    }:
        locked = pending["locked_params"]
        try:
            draft = await load_draft(state.business, context, locked["draftId"])
        except BusinessApiError as exc:
            if exc.http_status != 404:
                raise
            draft = None
        if draft is None or any(locked.get(k) != v for k, v in draft_lock(draft).items()):
            # Resolve the real interrupt through its rejection path before returning HTTP 409.
            await state.graph.ainvoke(
                Command(resume={entry.interrupt_id: {"decisions": [{"type": "reject"}]}}),
                graph_config(str(context.thread_id)),
                context=context,
                interrupt_after=["tools" if retry_count else "ApproveOrReject.after_model"],
            )
            raise stale()
        if pending["action_name"] == "publish_task":
            fields = editable_fields(draft)
            if draft.route_hint:
                fields["routeHint"] = draft.route_hint
            context = replace(context, approved_draft_fields=fields)
    return (
        [
            entry.model_copy(
                update={"status": "resolved", "payload": {"decisions": [{"type": decision}]}}
            ),
        ],
        context,
        None,
    )


async def prepare_input(
    state: State, body: RunAgentInput, context: AgentRuntimeContext, snapshot: StateSnapshot
) -> tuple[RunAgentInput, AgentRuntimeContext, Any, bool]:
    props = body.forwarded_props or {}
    if not isinstance(props, dict):
        raise ApiError(AgentErrorCode.VALIDATION_FAILED, "forwardedProps 必须是对象")
    has_resume = bool(body.resume)
    has_user_message = bool(body.messages and body.messages[-1].role == "user")
    has_user_action = "userAction" in props and props["userAction"] is not None
    triggers = has_resume + has_user_message + has_user_action
    if triggers == 0:
        raise ApiError(AgentErrorCode.VALIDATION_FAILED, "请提供消息、界面操作或中断恢复内容")
    if triggers > 1:
        raise ApiError(
            AgentErrorCode.VALIDATION_FAILED,
            "单次请求只能提供消息、界面操作或中断恢复中的一种",
        )

    latest: UserMessage | None = None
    resume: list[ResumeEntry] | None = None
    replay = None
    pending = open_interrupts(snapshot)
    task = snapshot.values.get("active_task_context") or {}
    viewed = ThreadReferences(
        draft_id=snapshot.values.get("active_draft_id"),
        draft_version=snapshot.values.get("active_draft_version"),
        task_id=task.get("task_id"),
        terms_version=task.get("terms_version"),
        proof_id=task.get("proof_id"),
    )
    context = replace(context, previous=viewed, native_proof_id=task.get("native_proof_id"))
    if has_resume:
        assert body.resume is not None
        resume, context, replay = await prepare_resume(state, body.resume, context, snapshot)
    elif has_user_action:
        if pending:
            raise ApiError(
                AgentErrorCode.INTERRUPT_PENDING,
                "当前会话有待处理的审批或提问，请先完成确认、取消或回复",
            )
        try:
            action = UserAction.model_validate(props["userAction"])
            refs = ViewedRecords.model_validate(action.context)
            native_proof = (
                context.native_proof_id if refs.task_id in (None, viewed.task_id) else None
            )
            context = replace(
                context, selection=refs, native_proof_id=refs.proof_id or native_proof
            )
        except ValidationError as exc:
            raise ApiError(AgentErrorCode.VALIDATION_FAILED, "无效的 A2UI 动作") from exc
        content = json.dumps(action.model_dump(by_alias=True), ensure_ascii=False)
        if len(content) > 8_000:
            raise ApiError(AgentErrorCode.VALIDATION_FAILED, "A2UI 动作数据过长")
        latest = UserMessage(
            id=f"action_{uuid4().hex}",
            content="界面操作数据\n" + strip_credentials(content, context.bearer_token),
        )
    else:
        latest = read_user_message(body, context.bearer_token)
        assert latest is not None
        if pending:
            if (
                pending[0].value.get("type") == "ask_user"
                and snapshot.values.get("pending_approval") is None
            ):
                resume = [
                    ResumeEntry(
                        interrupt_id=pending[0].id, status="resolved", payload=latest.content
                    )
                ]
                latest = None
            else:
                raise ApiError(
                    AgentErrorCode.INTERRUPT_PENDING,
                    "当前会话有待处理的审批或重试，请先确认或取消",
                )

    return (
        RunAgentInput(
            thread_id=body.thread_id,
            run_id=body.run_id,
            messages=[latest] if latest else [],
            protocol_version="1.0",
            resume=resume,
        ),
        context,
        replay,
        has_user_action,
    )


async def stream_events(
    request: Request,
    input: RunAgentInput,
    context: AgentRuntimeContext,
    snapshot: StateSnapshot,
    replay: Any,
    *,
    internal_user_action: bool = False,
) -> AsyncGenerator[str]:
    state = request.app.state
    encoder = EventEncoder(request.headers.get("Accept", ""))
    if replay is not None:
        yield encoder.encode(RunStartedEvent(thread_id=input.thread_id, run_id=input.run_id))
        yield encoder.encode(
            RunFinishedEvent.model_validate(
                {
                    "threadId": input.thread_id,
                    "runId": input.run_id,
                    "result": replay,
                    "outcome": {"type": "success"},
                }
            )
        )
        return

    callbacks = state.tracing.callbacks(context.trace_id, context.thread_id, context.user_id)
    agent = CampusUiAgent(
        state.graph,
        context,
        config={"callbacks": callbacks},
        internal_user_action=internal_user_action,
    )
    queue: asyncio.Queue[str | None] = asyncio.Queue(maxsize=16)
    key = (context.user_id, input.thread_id, input.run_id)

    async def stream() -> None:
        try:
            with tracing_context(enabled=False):
                async for event in agent.events(input, snapshot):
                    await queue.put(encoder.encode(event))
                    if (
                        not internal_user_action
                        and input.messages
                        and isinstance(event, RunFinishedEvent)
                        and event.outcome
                        and event.outcome.type == "success"
                    ):
                        content = input.messages[-1].content
                        if isinstance(content, str):
                            state.memories.schedule(context, content)
        except asyncio.CancelledError:
            raise
        except Exception as exc:
            logger.warning(
                "Agent response failed trace_id=%s error_type=%s",
                context.trace_id,
                type(exc).__name__,
            )
            await queue.put(
                encoder.encode(
                    RunErrorEvent(
                        code=AgentErrorCode.AGENT_RUN_FAILED,
                        message="会话执行失败，请重试",
                    )
                )
            )
        else:
            if agent.final_state is not None:
                content = (
                    input.messages[-1].content
                    if input.messages and not internal_user_action
                    else None
                )
                preview = content[:160] if isinstance(content, str) else None
                try:
                    await state.threads.touch(
                        context, preview, agent.final_state.values.get("active_draft_id")
                    )
                except SQLAlchemyError as exc:
                    logger.warning(
                        "Thread index update failed trace_id=%s error_type=%s",
                        context.trace_id,
                        type(exc).__name__,
                    )
        finally:
            if (running := asyncio.current_task()) is not None and not running.cancelling():
                await queue.put(None)

    task = asyncio.create_task(stream())
    state.runs[key] = task
    try:
        while True:
            next_event = asyncio.create_task(queue.get())
            try:
                done, _ = await asyncio.wait(
                    (task, next_event), return_when=asyncio.FIRST_COMPLETED
                )
                if next_event not in done:
                    if task.cancelled():
                        yield encoder.encode(
                            RunErrorEvent(
                                code=AgentErrorCode.RUN_CANCELLED, message="已取消本次会话执行"
                            )
                        )
                    break
                event = next_event.result()
                if event is None:
                    break
                yield event
            finally:
                if not next_event.done():
                    next_event.cancel()
                    with suppress(asyncio.CancelledError):
                        await next_event
    finally:
        state.runs.pop(key, None)
        if not task.done():
            task.cancel()
        with suppress(asyncio.CancelledError):
            await task


class RunStreamResponse(StreamingResponse):
    def __init__(self, events: AsyncGenerator[str], release: ExitStack) -> None:
        super().__init__(
            events,
            media_type="text/event-stream",
            headers={"Cache-Control": "no-store", "X-Accel-Buffering": "no"},
        )
        self.events = events
        self.release = release

    async def __call__(self, scope: Scope, receive: Receive, send: Send) -> None:
        # Header transmission can fail before the generator executes its first line.
        with self.release:
            async with aclosing(self.events):
                await super().__call__(scope, receive, send)


async def produce_events(
    request: Request,
    input: RunAgentInput,
    context: AgentRuntimeContext,
    snapshot: StateSnapshot,
    replay: Any,
    release: ExitStack,
    *,
    internal_user_action: bool = False,
) -> AsyncGenerator[str]:
    try:
        async with aclosing(
            stream_events(
                request,
                input,
                context,
                snapshot,
                replay,
                internal_user_action=internal_user_action,
            )
        ) as events:
            async for event in events:
                yield event
    finally:
        release.close()


@router.post("/{threadId}/runs/stream")
async def run_stream(
    request: Request, context: Runtime, thread: OwnedThread, body: RunAgentInput
) -> StreamingResponse:
    if body.thread_id != thread.thread_id or not RUN_ID.fullmatch(body.run_id):
        raise ApiError(AgentErrorCode.VALIDATION_FAILED, "会话路径或运行标识无效")
    state = request.app.state
    if state.models.main_agent is None:
        raise ApiError(AgentErrorCode.SERVICE_UNAVAILABLE, "主模型尚未配置")
    acquire_thread(state.active_threads, thread.thread_id)
    release = ExitStack()
    release.callback(state.active_threads.discard, thread.thread_id)
    try:
        if not await state.threads.get(context):
            raise ApiError(AgentErrorCode.RESOURCE_NOT_FOUND, "会话不存在")
        context = replace(context, run_id=body.run_id)
        snapshot = await state.graph.aget_state(graph_config(thread.thread_id))
        input, context, replay, internal_user_action = await prepare_input(
            state, body, context, snapshot
        )
        return RunStreamResponse(
            produce_events(
                request,
                input,
                context,
                snapshot,
                replay,
                release,
                internal_user_action=internal_user_action,
            ),
            release,
        )
    except BaseException:
        release.close()
        raise


@router.post("/{threadId}/runs/{runId}/cancel")
async def cancel_run(
    request: Request, context: Runtime, thread: OwnedThread, runId: str
) -> JSONResponse:
    task = request.app.state.runs.get((context.user_id, thread.thread_id, runId))
    if not task or task.done():
        raise ApiError(AgentErrorCode.RESOURCE_NOT_FOUND, "运行中的会话不存在")
    task.cancel()
    return reply(request, {"runId": runId, "cancelled": True})
