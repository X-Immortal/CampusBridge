import json
from dataclasses import dataclass, replace
from typing import Annotated, Self
from uuid import uuid4

from ag_ui.core import ResumeEntry, RunAgentInput, UserMessage
from langgraph.types import Interrupt, StateSnapshot
from pydantic import StringConstraints, TypeAdapter, ValidationError, model_validator

from campusbridge_agent.auth.privacy import strip_credentials
from campusbridge_agent.errors import AgentErrorCode, ApiError
from campusbridge_agent.harness.resume import ApprovalResolver
from campusbridge_agent.harness.state import ApprovalDecision, ApprovalReply, InterruptReason
from campusbridge_agent.runtime import AgentRuntimeContext
from campusbridge_agent.schemas import (
    ApiModel,
    Identifier,
    JsonObject,
    ThreadReferences,
    ViewedRecords,
)
from campusbridge_agent.ui.components import Event

INPUT_LIMIT = 8_000
USER_TEXT = TypeAdapter(
    Annotated[str, StringConstraints(strict=True, max_length=INPUT_LIMIT, pattern=r"\S")]
)


class UserAction(Event):
    surface_id: Identifier
    source_component_id: Identifier


class ForwardedProps(ApiModel):
    user_action: UserAction | None = None


class StreamInput(RunAgentInput):
    run_id: Identifier
    forwarded_props: ForwardedProps | None = None

    @property
    def user_action(self) -> UserAction | None:
        return self.forwarded_props.user_action if self.forwarded_props else None

    @property
    def user_message(self) -> UserMessage | None:
        last = self.messages[-1] if self.messages else None
        return last if isinstance(last, UserMessage) else None

    @model_validator(mode="after")
    def check_trigger(self) -> Self:
        sources = (bool(self.resume), self.user_message is not None, self.user_action is not None)
        if sum(sources) != 1:
            raise ValueError("每次请求须提供消息、界面操作或中断恢复中的一种")
        return self


@dataclass(frozen=True)
class PreparedRun:
    input: RunAgentInput
    context: AgentRuntimeContext
    snapshot: StateSnapshot
    replay: JsonObject | None = None
    internal_user_action: bool = False


def thread_context(context: AgentRuntimeContext, snapshot: StateSnapshot) -> AgentRuntimeContext:
    task = snapshot.values.get("active_task_context") or {}
    viewed = ThreadReferences(
        draft_id=snapshot.values.get("active_draft_id"),
        draft_version=snapshot.values.get("active_draft_version"),
        task_id=task.get("task_id"),
        terms_version=task.get("terms_version"),
        proof_id=task.get("proof_id"),
    )
    return replace(context, previous=viewed, native_proof_id=task.get("native_proof_id"))


def read_action(
    action: UserAction, context: AgentRuntimeContext
) -> tuple[UserMessage, AgentRuntimeContext]:
    try:
        refs = ViewedRecords.model_validate(action.context)
    except ValidationError as exc:
        raise ApiError(AgentErrorCode.VALIDATION_FAILED, "无效的 A2UI 动作") from exc
    content = action.model_dump_json(by_alias=True)
    if len(content) > INPUT_LIMIT:
        raise ApiError(AgentErrorCode.VALIDATION_FAILED, "A2UI 动作数据过长")
    message = UserMessage(
        id=f"action_{uuid4().hex}",
        content="界面操作数据\n" + strip_credentials(content, context.bearer_token),
    )
    return message, context.select(refs)


def read_text(value: object, context: AgentRuntimeContext) -> str:
    try:
        text = USER_TEXT.validate_python(value)
    except ValidationError as exc:
        raise ApiError(
            AgentErrorCode.VALIDATION_FAILED, f"消息须为 1 至 {INPUT_LIMIT} 字的文本"
        ) from exc
    return strip_credentials(text, context.bearer_token)


def question_reply(entry: ResumeEntry, context: AgentRuntimeContext) -> ResumeEntry:
    payload = None if entry.status == "cancelled" else entry.payload
    if isinstance(payload, str):
        payload = read_text(payload, context)
    elif payload is not None:
        encoded = json.dumps(payload, ensure_ascii=False)
        if len(encoded) > INPUT_LIMIT:
            raise ApiError(AgentErrorCode.VALIDATION_FAILED, "表单回复过长")
        payload = json.loads(strip_credentials(encoded, context.bearer_token))
    return ResumeEntry(interrupt_id=entry.interrupt_id, status="resolved", payload=payload)


def prepare_questions(
    pending: dict[str, Interrupt],
    entries: list[ResumeEntry],
    context: AgentRuntimeContext,
) -> tuple[list[ResumeEntry], AgentRuntimeContext]:
    ids = {item.interrupt_id for item in entries}
    if len(ids) != len(entries) or not ids <= pending.keys():
        raise ApiError(AgentErrorCode.VALIDATION_FAILED, "表单中断编号重复或无效")
    first = pending[entries[0].interrupt_id]
    context = context.select(ViewedRecords.model_validate(first.value["selection"]))
    replies = [question_reply(entry, context) for entry in entries]
    text = "\n".join(item.payload for item in replies if isinstance(item.payload, str))
    return replies, replace(context, user_text=text or None)


async def prepare_approval(
    approvals: ApprovalResolver,
    entry: ResumeEntry,
    raw: Interrupt | None,
    context: AgentRuntimeContext,
    snapshot: StateSnapshot,
) -> tuple[list[ResumeEntry], AgentRuntimeContext, JsonObject | None]:
    try:
        answer = ApprovalReply.model_validate(entry.payload)
    except ValidationError as exc:
        message = "审批仅接受 approve 或 reject" if raw else "中断编号或恢复内容无效"
        raise ApiError(AgentErrorCode.VALIDATION_FAILED, message) from exc
    decision = ApprovalDecision.REJECT if entry.status == "cancelled" else answer.decisions[0].type
    context, replay = await approvals.resolve(context, snapshot, raw, answer.approval_id, decision)
    if replay is not None:
        return [], context, replay
    resolved = ResumeEntry(
        interrupt_id=entry.interrupt_id,
        status="resolved",
        payload={"decisions": [{"type": decision.value}]},
    )
    return [resolved], context, None


async def prepare_input(
    approvals: ApprovalResolver,
    body: StreamInput,
    context: AgentRuntimeContext,
    snapshot: StateSnapshot,
) -> PreparedRun:
    context = thread_context(context, snapshot)
    pending = {item.id: item for item in snapshot.interrupts}
    questions = (
        bool(pending)
        and not snapshot.values.get("pending_approval")
        and all(item.value.get("type") == InterruptReason.ASK_USER for item in pending.values())
    )
    action = body.user_action
    last = body.user_message
    resume = body.resume
    latest = None
    replay = None
    if pending and not resume:
        if not questions or len(pending) != 1 or last is None:
            raise ApiError(
                AgentErrorCode.INTERRUPT_PENDING,
                "当前会话有待处理的审批或提问，请先完成确认、取消或回复",
            )
        if not isinstance(last.content, str):
            raise ApiError(AgentErrorCode.VALIDATION_FAILED, "消息须为文本")
        resume = [
            ResumeEntry(interrupt_id=next(iter(pending)), status="resolved", payload=last.content)
        ]

    if resume:
        raw = pending.get(resume[0].interrupt_id)
        if questions and (raw or len(resume) > 1):
            resume, context = prepare_questions(pending, resume, context)
        elif len(resume) == 1:
            # A completed approval can be replayed even if another question is now pending.
            resume, context, replay = await prepare_approval(
                approvals, resume[0], raw, context, snapshot
            )
        else:
            raise ApiError(AgentErrorCode.VALIDATION_FAILED, "每次只接受一条审批回复")
    elif action is not None:
        latest, context = read_action(action, context)
    else:
        assert last is not None
        text = read_text(last.content, context)
        context = replace(context, user_text=text)
        latest = UserMessage(id=f"user_{uuid4().hex}", content=text)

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
        internal_user_action=action is not None,
    )
