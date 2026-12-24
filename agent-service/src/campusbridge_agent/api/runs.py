import json
import logging
import re
from dataclasses import replace
from typing import Annotated, Any
from uuid import uuid4

from ag_ui.core import (
    ResumeEntry,
    RunAgentInput,
    UserMessage,
)
from fastapi import APIRouter, Depends, Request
from fastapi.responses import JSONResponse, StreamingResponse
from langchain_core.messages import AIMessage
from langgraph.types import Command, StateSnapshot
from pydantic import Field, JsonValue, ValidationError
from starlette.datastructures import State

from campusbridge_agent.api.dependencies import OwnedThread, Runtime
from campusbridge_agent.api.responses import reply
from campusbridge_agent.api.stream import PreparedRun, RunStreamResponse, stream_events
from campusbridge_agent.api.thread_lock import exclusive_thread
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
) -> PreparedRun:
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

    return PreparedRun(
        input=RunAgentInput(
            thread_id=body.thread_id,
            run_id=body.run_id,
            messages=[latest] if latest else [],
            protocol_version="1.0",
            resume=resume,
        ),
        context=context,
        snapshot=snapshot,
        replay=replay,
        internal_user_action=has_user_action,
    )


@router.post("/{threadId}/runs/stream", dependencies=[Depends(exclusive_thread)])
async def run_stream(
    request: Request, context: Runtime, thread: OwnedThread, body: RunAgentInput
) -> StreamingResponse:
    if body.thread_id != thread.thread_id or not RUN_ID.fullmatch(body.run_id):
        raise ApiError(AgentErrorCode.VALIDATION_FAILED, "会话路径或运行标识无效")
    state = request.app.state
    if state.models.main_agent is None:
        raise ApiError(AgentErrorCode.SERVICE_UNAVAILABLE, "主模型尚未配置")
    context = replace(context, run_id=body.run_id)
    snapshot = await state.graph.aget_state(graph_config(thread.thread_id))
    run = await prepare_input(state, body, context, snapshot)
    return RunStreamResponse(stream_events(request, run))


@router.post("/{threadId}/runs/{runId}/cancel")
async def cancel_run(
    request: Request, context: Runtime, thread: OwnedThread, runId: str
) -> JSONResponse:
    task = request.app.state.runs.get((context.user_id, thread.thread_id, runId))
    if not task or task.done():
        raise ApiError(AgentErrorCode.RESOURCE_NOT_FOUND, "运行中的会话不存在")
    task.cancel()
    return reply(request, {"runId": runId, "cancelled": True})
