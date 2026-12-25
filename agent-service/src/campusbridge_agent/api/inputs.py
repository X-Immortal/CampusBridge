import json
from dataclasses import dataclass, replace
from uuid import uuid4

from ag_ui.core import ResumeEntry, RunAgentInput, UserMessage
from langgraph.types import Interrupt, StateSnapshot
from pydantic import Field, ValidationError

from campusbridge_agent.auth.privacy import strip_credentials
from campusbridge_agent.errors import AgentErrorCode, ApiError
from campusbridge_agent.harness.resume import ApprovalResolver
from campusbridge_agent.harness.state import ApprovalDecision, ApprovalReply, InterruptReason
from campusbridge_agent.runtime import AgentRuntimeContext
from campusbridge_agent.schemas import ApiInput, JsonObject, ThreadReferences, ViewedRecords


@dataclass(frozen=True)
class PreparedRun:
    input: RunAgentInput
    context: AgentRuntimeContext
    snapshot: StateSnapshot
    replay: JsonObject | None = None
    internal_user_action: bool = False

    @property
    def user_text(self) -> str | None:
        if self.internal_user_action:
            return None
        if self.input.messages:
            content = self.input.messages[-1].content
            return content if isinstance(content, str) else None
        # Only free-text answers represent user speech. Form data and approvals stay structured.
        return (
            "\n".join(
                item.payload for item in self.input.resume or [] if isinstance(item.payload, str)
            )
            or None
        )


class UserAction(ApiInput):
    name: str = Field(min_length=1, max_length=80)
    surface_id: str = Field(min_length=1, max_length=80)
    source_component_id: str = Field(min_length=1, max_length=80)
    context: JsonObject = Field(default_factory=dict)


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
    value: object, context: AgentRuntimeContext
) -> tuple[UserMessage, AgentRuntimeContext]:
    try:
        action = UserAction.model_validate(value)
        refs = ViewedRecords.model_validate(action.context)
    except ValidationError as exc:
        raise ApiError(AgentErrorCode.VALIDATION_FAILED, "无效的 A2UI 动作") from exc
    content = action.model_dump_json(by_alias=True)
    if len(content) > 8_000:
        raise ApiError(AgentErrorCode.VALIDATION_FAILED, "A2UI 动作数据过长")
    message = UserMessage(
        id=f"action_{uuid4().hex}",
        content="界面操作数据\n" + strip_credentials(content, context.bearer_token),
    )
    return message, context.select(refs)


def is_question(raw: Interrupt, snapshot: StateSnapshot) -> bool:
    return (
        not snapshot.values.get("pending_approval")
        and raw.value.get("type") == InterruptReason.ASK_USER
    )


def restore_selection(raw: Interrupt, context: AgentRuntimeContext) -> AgentRuntimeContext:
    return context.select(ViewedRecords.model_validate(raw.value["selection"]))


def question_reply(entry: ResumeEntry, context: AgentRuntimeContext) -> ResumeEntry:
    payload = None if entry.status == "cancelled" else entry.payload
    encoded = json.dumps(payload, ensure_ascii=False)
    if len(encoded) > 8_000:
        raise ApiError(AgentErrorCode.VALIDATION_FAILED, "表单回复过长")
    return entry.model_copy(
        update={
            "status": "resolved",
            "payload": json.loads(strip_credentials(encoded, context.bearer_token)),
        }
    )


async def prepare_resume(
    approvals: ApprovalResolver,
    resume: list[ResumeEntry],
    context: AgentRuntimeContext,
    snapshot: StateSnapshot,
) -> tuple[list[ResumeEntry], AgentRuntimeContext, JsonObject | None]:
    pending = {item.id: item for item in snapshot.interrupts}
    entry = resume[0]
    raw = pending.get(entry.interrupt_id)
    if raw and all(is_question(item, snapshot) for item in snapshot.interrupts):
        ids = {item.interrupt_id for item in resume}
        if len(ids) != len(resume) or not ids <= pending.keys():
            raise ApiError(AgentErrorCode.VALIDATION_FAILED, "表单中断编号重复或无效")
        context = restore_selection(raw, context)
        return [question_reply(item, context) for item in resume], context, None

    if len(resume) != 1:
        raise ApiError(AgentErrorCode.VALIDATION_FAILED, "每次只接受一条审批回复")
    try:
        answer = ApprovalReply.model_validate(entry.payload)
    except ValidationError as exc:
        raise ApiError(AgentErrorCode.VALIDATION_FAILED, "审批仅接受 approve 或 reject") from exc
    decision = ApprovalDecision.REJECT if entry.status == "cancelled" else answer.decisions[0].type
    context, replay = await approvals.resolve(context, snapshot, raw, answer.approval_id, decision)
    if replay is not None:
        return [], context, replay
    resolved = entry.model_copy(
        update={"status": "resolved", "payload": {"decisions": [{"type": decision.value}]}}
    )
    return [resolved], context, None


async def prepare_input(
    approvals: ApprovalResolver,
    body: RunAgentInput,
    context: AgentRuntimeContext,
    snapshot: StateSnapshot,
) -> PreparedRun:
    props = body.forwarded_props if body.forwarded_props is not None else {}
    if not isinstance(props, dict):
        raise ApiError(AgentErrorCode.VALIDATION_FAILED, "forwardedProps 必须是对象")
    action = props.get("userAction")
    last = body.messages[-1] if body.messages and body.messages[-1].role == "user" else None
    triggers = bool(body.resume) + (last is not None) + (action is not None)
    if triggers == 0:
        raise ApiError(AgentErrorCode.VALIDATION_FAILED, "请提供消息、界面操作或中断恢复内容")
    if triggers > 1:
        raise ApiError(
            AgentErrorCode.VALIDATION_FAILED,
            "单次请求只能提供消息、界面操作或中断恢复中的一种",
        )

    context = thread_context(context, snapshot)
    pending = snapshot.interrupts
    latest = None
    resume = None
    replay = None
    if body.resume:
        resume, context, replay = await prepare_resume(approvals, body.resume, context, snapshot)
    elif pending and (
        action is not None or len(pending) != 1 or not is_question(pending[0], snapshot)
    ):
        raise ApiError(
            AgentErrorCode.INTERRUPT_PENDING,
            "当前会话有待处理的审批或提问，请先完成确认、取消或回复",
        )
    elif action is not None:
        latest, context = read_action(action, context)
    else:
        assert last is not None
        if (
            not isinstance(last.content, str)
            or not last.content.strip()
            or len(last.content) > 8_000
        ):
            raise ApiError(AgentErrorCode.VALIDATION_FAILED, "消息须为 1 至 8000 字的文本")
        content = strip_credentials(last.content, context.bearer_token)
        if pending:
            context = restore_selection(pending[0], context)
            resume = [ResumeEntry(interrupt_id=pending[0].id, status="resolved", payload=content)]
        else:
            latest = UserMessage(id=f"user_{uuid4().hex}", content=content)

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
