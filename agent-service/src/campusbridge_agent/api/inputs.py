import json
from dataclasses import dataclass
from datetime import UTC, datetime
from typing import Annotated, Self
from uuid import uuid4

from a2ui.core.schema.v0_9.client_to_server import A2uiClientDataModel
from ag_ui.core import ResumeEntry, RunAgentInput, UserMessage
from langchain_core.messages import HumanMessage
from langgraph.types import Interrupt, StateSnapshot
from pydantic import (
    Field,
    JsonValue,
    StrictBool,
    StringConstraints,
    TypeAdapter,
    ValidationError,
    model_validator,
)

from campusbridge_agent.auth.privacy import strip_credentials
from campusbridge_agent.errors import AgentErrorCode, ApiError
from campusbridge_agent.harness.resume import ApprovalResolver
from campusbridge_agent.harness.state import ApprovalDecision, ApprovalReply, InterruptReason
from campusbridge_agent.runtime import AgentRuntimeContext, TurnReferences
from campusbridge_agent.schemas import (
    INPUT_LIMIT,
    ApiInput,
    ApiModel,
    Identifier,
    JsonObject,
    PositiveId,
    ThreadReferences,
    ViewedRecords,
)
from campusbridge_agent.ui.canvas import canvas_edits
from campusbridge_agent.ui.components import UserAction
from campusbridge_agent.ui.questions import (
    Answer,
    QuestionAnswer,
    QuestionCard,
    unanswered_questions,
)

USER_TEXT = TypeAdapter(
    Annotated[str, StringConstraints(strict=True, max_length=INPUT_LIMIT, pattern=r"\S")]
)


class ForwardedProps(ApiModel):
    user_action: UserAction | QuestionAnswer | None = None
    references: ViewedRecords | None = None
    a2ui_client_data_model: A2uiClientDataModel | None = Field(
        default=None, alias="a2uiClientDataModel"
    )
    canvas_revisions: dict[Identifier, PositiveId] = Field(default_factory=dict)
    continuing: StrictBool = Field(default=False, alias="continue")

    @property
    def selection(self) -> ViewedRecords | None:
        if isinstance(self.user_action, UserAction):
            return ViewedRecords.model_validate(self.user_action.context.model_dump())
        return self.references


class SteerInput(ApiInput):
    messages: list[UserMessage] = Field(default_factory=list, max_length=1)
    forwarded_props: ForwardedProps | None = None

    @model_validator(mode="after")
    def check_message(self) -> Self:
        props = self.forwarded_props
        if bool(self.messages) == bool(props and props.user_action) or (props and props.continuing):
            raise ValueError("追加内容须为一条消息或界面答复")
        return self


class StreamInput(RunAgentInput):
    run_id: Identifier
    forwarded_props: ForwardedProps | None = None

    @property
    def user_action(self) -> UserAction | QuestionAnswer | None:
        return self.forwarded_props.user_action if self.forwarded_props else None

    @property
    def user_message(self) -> UserMessage | None:
        last = self.messages[-1] if self.messages else None
        return last if isinstance(last, UserMessage) else None

    @model_validator(mode="after")
    def check_trigger(self) -> Self:
        sources = (
            bool(self.resume),
            self.user_message is not None,
            self.user_action is not None,
            bool(self.forwarded_props and self.forwarded_props.continuing),
        )
        if sum(sources) != 1:
            raise ValueError("每次请求须提供消息、界面操作、继续或中断恢复中的一种")
        return self


@dataclass(frozen=True)
class PreparedRun:
    input: RunAgentInput
    context: AgentRuntimeContext
    snapshot: StateSnapshot
    replay: JsonObject | None = None


def thread_references(snapshot: StateSnapshot, selected: ViewedRecords | None) -> TurnReferences:
    task = snapshot.values.get("active_task_context") or {}
    viewed = ThreadReferences(
        draft_id=snapshot.values.get("active_draft_id"),
        draft_version=snapshot.values.get("active_draft_version"),
        task_id=task.get("task_id"),
        terms_version=task.get("terms_version"),
        proof_id=task.get("proof_id"),
    )
    if selected is None:
        return TurnReferences(viewed=viewed)
    return TurnReferences(selection=selected, viewed=selected.with_fallback(viewed))


def read_text(value: object, context: AgentRuntimeContext) -> str:
    try:
        text = USER_TEXT.validate_python(value)
    except ValidationError as exc:
        raise ApiError(
            AgentErrorCode.VALIDATION_FAILED, f"消息须为 1 至 {INPUT_LIMIT} 字的文本"
        ) from exc
    return strip_credentials(text, context.bearer_token)


def read_answer(card: QuestionCard, value: object, context: AgentRuntimeContext) -> JsonValue:
    try:
        answer = TypeAdapter(Answer).validate_python(value)
        card.check_answer(answer)
    except ValueError as exc:
        raise ApiError(AgentErrorCode.VALIDATION_FAILED, "答复与问题不匹配") from exc
    if isinstance(answer, str):
        return read_text(answer, context)
    encoded = json.dumps(answer, ensure_ascii=False)
    if len(encoded) > INPUT_LIMIT:
        raise ApiError(AgentErrorCode.VALIDATION_FAILED, "答复过长")
    return json.loads(strip_credentials(encoded, context.bearer_token))


def user_input(
    message: UserMessage | None,
    props: ForwardedProps | None,
    context: AgentRuntimeContext,
) -> HumanMessage:
    action = props.user_action if props else None
    metadata: JsonObject = {"references": context.refs.model_dump(exclude_none=True)}
    if isinstance(action, QuestionAnswer):
        original = context.run.questions.get(action.question_id)
        if original is None:
            raise ApiError(AgentErrorCode.BUSINESS_CONFLICT, "问题不存在或已经答复")
        card = QuestionCard.model_validate(original)
        answer = read_answer(card, action.answer, context)
        metadata.update(questionId=action.question_id, answer=answer)
        text = "用户答复\n" + json.dumps(
            {
                "questionId": action.question_id,
                "questions": original["questions"],
                "answer": answer,
            },
            ensure_ascii=False,
        )
        context.run.questions.pop(action.question_id)
    elif action:
        payload = strip_credentials(action.content, context.bearer_token)
        metadata["userAction"] = json.loads(payload)
        text = "界面操作数据\n" + payload
    else:
        assert message
        text = read_text(message.content, context)
    if context.run.canvas_edits:
        metadata["canvasEdits"] = [edit.model_dump() for edit in context.run.canvas_edits]
        context.run.canvas_edits.clear()
    return HumanMessage(
        id=f"user_{uuid4().hex}",
        content=text,
        response_metadata={**metadata, "createdAt": datetime.now(UTC).isoformat()},
    )


def prepare_questions(
    pending: dict[str, Interrupt],
    entries: list[ResumeEntry],
    context: AgentRuntimeContext,
    snapshot: StateSnapshot,
) -> list[ResumeEntry]:
    ids = {item.interrupt_id for item in entries}
    if len(ids) != len(entries) or any(
        key not in pending or pending[key].value.get("type") != InterruptReason.ASK_USER
        for key in ids
    ):
        raise ApiError(AgentErrorCode.VALIDATION_FAILED, "提问中断编号重复或无效")
    replies = []
    for entry in entries:
        question = QuestionCard.model_validate(pending[entry.interrupt_id].value["question"])
        payload = (
            None if entry.status == "cancelled" else read_answer(question, entry.payload, context)
        )
        replies.append(
            ResumeEntry(interrupt_id=entry.interrupt_id, status="resolved", payload=payload)
        )
    text = "\n".join(item.payload for item in replies if isinstance(item.payload, str))
    last = next(
        (m for m in reversed(snapshot.values["messages"]) if isinstance(m, HumanMessage)), None
    )
    refs = context.refs
    if last and (saved := last.response_metadata.get("references")):
        refs = TurnReferences.model_validate(saved).resume(refs.viewed)
    context.run.refs = refs
    if text:
        context.run.add_text(text)
    return replies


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
        payload={"type": decision.value},
    )
    return [resolved], context, None


async def prepare_input(
    approvals: ApprovalResolver,
    body: StreamInput,
    context: AgentRuntimeContext,
    snapshot: StateSnapshot,
) -> PreparedRun:
    props = body.forwarded_props
    context.run.refs = thread_references(snapshot, props.selection if props else None)
    context.run.continuing = bool(props and props.continuing)
    context.run.inline_ids = {
        m.response_metadata["surfaceId"]
        for m in snapshot.values.get("messages", [])
        if "surfaceId" in m.response_metadata
    }
    if props:
        context.run.canvas_edits = canvas_edits(
            snapshot.values.get("canvases", {}),
            props.a2ui_client_data_model,
            props.canvas_revisions,
            context.bearer_token,
        )
    context.run.questions = unanswered_questions(snapshot.values.get("messages", []))
    for message in context.run.inbox:
        if question_id := message.response_metadata.get("questionId"):
            context.run.questions.pop(question_id, None)
    pending = {item.id: item for item in snapshot.interrupts}
    resume = body.resume
    latest = None
    replay = None
    if pending and not resume:
        raise ApiError(
            AgentErrorCode.INTERRUPT_PENDING,
            "请先回答或停止等待中的提问，或处理当前工具确认",
        )
    if resume:
        raw = pending.get(resume[0].interrupt_id)
        if raw and raw.value.get("type") == InterruptReason.ASK_USER:
            resume = prepare_questions(pending, resume, context, snapshot)
        elif len(resume) == 1:
            # A completed approval can be replayed even if another question is now pending.
            resume, context, replay = await prepare_approval(
                approvals, resume[0], raw, context, snapshot
            )
        else:
            raise ApiError(AgentErrorCode.VALIDATION_FAILED, "每次只接受一条审批回复")
    elif context.run.continuing:
        if not snapshot.values.get("messages"):
            raise ApiError(AgentErrorCode.VALIDATION_FAILED, "当前会话没有可继续的内容")
    else:
        message = user_input(body.user_message, props, context)
        context.run.inbox.append(message)
        assert message.id
        latest = UserMessage(id=message.id, content=message.text)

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
    )
