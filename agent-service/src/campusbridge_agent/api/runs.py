import asyncio
import json
import logging
import re
from contextlib import suppress
from dataclasses import replace
from typing import Annotated, Literal
from uuid import uuid4

from ag_ui.core import (
    EventType,
    ResumeEntry,
    RunAgentInput,
    RunErrorEvent,
    RunFinishedEvent,
    RunStartedEvent,
    UserMessage,
)
from ag_ui.encoder import EventEncoder
from fastapi import APIRouter, Depends, Request
from fastapi.responses import StreamingResponse
from langchain_core.messages import AIMessage
from langsmith import tracing_context
from pydantic import BaseModel, ConfigDict, Field, JsonValue, ValidationError
from pydantic.alias_generators import to_camel
from sqlalchemy.exc import SQLAlchemyError

from campusbridge_agent.api.dependencies import OwnedThread, Runtime
from campusbridge_agent.api.responses import ApiError, reply
from campusbridge_agent.api.thread_lock import exclusive_thread
from campusbridge_agent.api.threads import graph_config, open_interrupts
from campusbridge_agent.auth.ephemeral import delivery_hints
from campusbridge_agent.auth.privacy import strip_credentials
from campusbridge_agent.harness.approval import param_digest
from campusbridge_agent.memory.schema import ExecutionStatus
from campusbridge_agent.ui.adapter import CampusUiAgent

router = APIRouter(prefix="/threads", tags=["runs"])
logger = logging.getLogger(__name__)
RUN_ID = re.compile(r"^[A-Za-z0-9_-]{1,80}$")


class Decision(BaseModel):
    model_config = ConfigDict(extra="forbid")
    type: Literal["approve", "reject"]


class ApprovalReply(BaseModel):
    model_config = ConfigDict(extra="forbid", alias_generator=to_camel)
    approval_id: str = Field(min_length=1, max_length=64)
    state_version: int = Field(ge=0, strict=True)
    decisions: Annotated[list[Decision], Field(min_length=1, max_length=1)]


class UserAction(BaseModel):
    model_config = ConfigDict(extra="forbid", alias_generator=to_camel)
    name: str = Field(min_length=1, max_length=80)
    surface_id: str = Field(min_length=1, max_length=80)
    source_component_id: str = Field(min_length=1, max_length=80)
    context: dict[str, JsonValue] = Field(default_factory=dict)


def stale() -> ApiError:
    return ApiError(409, "APPROVAL_STALE", "审批对应的会话状态已变更，请重新发起审批")


def read_user_message(body: RunAgentInput, token: str) -> UserMessage | None:
    last = next((message for message in reversed(body.messages) if message.role == "user"), None)
    if last is None:
        return None
    if not isinstance(last.content, str) or not last.content.strip() or len(last.content) > 8_000:
        raise ApiError(400, "VALIDATION_FAILED", "消息须为 1 至 8000 字的文本")
    return UserMessage(id=f"user_{uuid4().hex}", content=strip_credentials(last.content, token))


async def prepare_resume(state, body, context, snapshot):
    if len(body.resume) != 1:
        raise ApiError(400, "VALIDATION_FAILED", "每次恢复只接受一条中断回复")
    entry = body.resume[0]
    pending = snapshot.values.get("pending_approval")
    interrupts = open_interrupts(snapshot)
    raw = next((item for item in interrupts if item.id == entry.interrupt_id), None)
    if raw and raw.value.get("type") == "ask_user" and pending is None:
        payload = None if entry.status == "cancelled" else entry.payload
        encoded = json.dumps(payload, ensure_ascii=False)
        if len(encoded) > 8_000:
            raise ApiError(400, "VALIDATION_FAILED", "表单回复过长")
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
        raise ApiError(400, "VALIDATION_FAILED", "审批仅接受 approve 或 reject 及原版本号") from exc
    version = snapshot.values.get("state_version", 0)
    if not pending or pending["approval_id"] != answer.approval_id or raw is None:
        saved = await state.executions.get(context, answer.approval_id)
        if (
            saved
            and saved["status"] == ExecutionStatus.SUCCEEDED
            and saved["result_summary"]["stateVersion"] == answer.state_version
            and entry.status == "resolved"
            and answer.decisions[0].type == "approve"
        ):
            return [], context, saved["result_summary"]["result"]
        raise stale()
    if answer.state_version != version or pending["state_version"] != version:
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
    decision = "reject" if entry.status == "cancelled" else answer.decisions[0].type
    retry_count = (
        raw.value.get("retryCount", 0) if raw.value.get("type") == "authentication_required" else 0
    )
    logger.info(
        "Approval decision trace_id=%s action=%s decision=%s",
        context.trace_id,
        pending["action_name"],
        decision,
    )
    context = replace(context, approved_id=pending["approval_id"], auth_retry_count=retry_count)
    return (
        [
            entry.model_copy(
                update={"status": "resolved", "payload": {"decisions": [{"type": decision}]}}
            ),
        ],
        context,
        None,
    )


async def prepare_input(state, body, context, snapshot):
    latest = read_user_message(body, context.bearer_token) if not body.resume else None
    props = body.forwarded_props or {}
    if not isinstance(props, dict):
        raise ApiError(400, "VALIDATION_FAILED", "forwardedProps 必须是对象")
    if not body.resume and latest is None and "userAction" in props:
        try:
            action = UserAction.model_validate(props["userAction"])
        except ValidationError as exc:
            raise ApiError(400, "VALIDATION_FAILED", "无效的 A2UI 动作") from exc
        content = json.dumps(action.model_dump(by_alias=True), ensure_ascii=False)
        if len(content) > 8_000:
            raise ApiError(400, "VALIDATION_FAILED", "A2UI 动作数据过长")
        latest = UserMessage(
            id=f"user_{uuid4().hex}",
            content="界面操作数据\n" + strip_credentials(content, context.bearer_token),
        )
    replay = None
    if body.resume:
        resume, context, replay = await prepare_resume(state, body, context, snapshot)
    else:
        resume = None
        pending = open_interrupts(snapshot)
        if latest and pending and pending[0].value.get("type") == "ask_user":
            resume = [
                ResumeEntry(interrupt_id=pending[0].id, status="resolved", payload=latest.content)
            ]
            latest = None

    return (
        RunAgentInput(
            thread_id=context.thread_id,
            run_id=body.run_id,
            messages=[latest] if latest else [],
            protocol_version="1.0",
            resume=resume,
        ),
        context,
        replay,
    )


async def produce_events(request: Request, input, context, snapshot, replay):
    state = request.app.state
    encoder = EventEncoder(request.headers.get("Accept"))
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
    agent = CampusUiAgent(state.graph, context, config={"callbacks": callbacks})
    queue: asyncio.Queue = asyncio.Queue(maxsize=16)
    finished = object()
    key = (context.user_id, input.thread_id, input.run_id)

    async def stream():
        ephemeral = delivery_hints.set([])
        try:
            with tracing_context(enabled=False):
                async for event in agent.events(input, snapshot):
                    await queue.put(encoder.encode(event))
                    if (
                        input.messages
                        and event.type == EventType.RUN_FINISHED
                        and event.outcome
                        and event.outcome.type == "success"
                    ):
                        state.memories.schedule(context, input.messages[-1].content)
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
                        code="AGENT_RUN_FAILED",
                        message="会话执行失败，请重试",
                    )
                )
            )
        else:
            if input.messages:
                try:
                    await state.threads.touch(context, input.messages[-1].content[:160])
                except SQLAlchemyError as exc:
                    logger.warning(
                        "Thread index update failed trace_id=%s error_type=%s",
                        context.trace_id,
                        type(exc).__name__,
                    )
        finally:
            delivery_hints.reset(ephemeral)
            if not asyncio.current_task().cancelling():
                await queue.put(finished)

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
                            RunErrorEvent(code="RUN_CANCELLED", message="已取消本次会话执行")
                        )
                    break
                event = next_event.result()
                if event is finished:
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


@router.post("/{threadId}/runs/stream", dependencies=[Depends(exclusive_thread)])
async def run_stream(request: Request, context: Runtime, thread: OwnedThread, body: RunAgentInput):
    if body.thread_id != thread.thread_id or not RUN_ID.fullmatch(body.run_id):
        raise ApiError(400, "VALIDATION_FAILED", "会话路径或运行标识无效")
    state = request.app.state
    if state.models.main_agent is None:
        raise ApiError(503, "SERVICE_UNAVAILABLE", "主模型尚未配置")
    context = replace(context, run_id=body.run_id)
    snapshot = await state.graph.aget_state(graph_config(thread.thread_id))
    input, context, replay = await prepare_input(state, body, context, snapshot)
    return StreamingResponse(
        produce_events(request, input, context, snapshot, replay),
        media_type="text/event-stream",
        headers={"Cache-Control": "no-store", "X-Accel-Buffering": "no"},
    )


@router.post("/{threadId}/runs/{runId}/cancel")
async def cancel_run(request: Request, context: Runtime, thread: OwnedThread, runId: str):
    task = request.app.state.runs.get((context.user_id, thread.thread_id, runId))
    if not task or task.done():
        raise ApiError(404, "RESOURCE_NOT_FOUND", "运行中的会话不存在")
    task.cancel()
    return reply(request, {"runId": runId, "cancelled": True})
