import json
from base64 import b64decode
from dataclasses import dataclass
from datetime import UTC, datetime
from functools import cached_property
from io import BytesIO
from typing import Annotated, Self
from uuid import uuid4

from a2ui.core.schema.v0_9.client_to_server import A2uiClientAction, A2uiClientDataModel
from ag_ui.core import (
    DataSource,
    ImagePart,
    Message,
    ResumeEntry,
    RunAgentInput,
    TextPart,
    UserMessage,
)
from langchain_core.messages import ContentBlock, HumanMessage
from langgraph.types import Interrupt, StateSnapshot
from PIL import Image
from pydantic import (
    Field,
    JsonValue,
    StrictBool,
    StringConstraints,
    TypeAdapter,
    ValidationError,
    model_validator,
)

from campusbridge_agent.errors import AgentErrorCode, ApiError
from campusbridge_agent.harness.state import ApprovalReply, InterruptReason
from campusbridge_agent.runtime import AgentRuntimeContext, RunState
from campusbridge_agent.schemas import (
    INPUT_LIMIT,
    ApiInput,
    BusinessReference,
    Identifier,
    JsonObject,
    PositiveId,
)
from campusbridge_agent.threads import PendingInput
from campusbridge_agent.ui.questions import (
    Answer,
    QuestionAnswer,
    QuestionCard,
    unanswered_questions,
)

USER_TEXT = TypeAdapter(
    Annotated[str, StringConstraints(strict=True, max_length=INPUT_LIMIT, pattern=r"\S")]
)


class UserAction(A2uiClientAction):
    """Clients may omit the action timestamp and empty context."""

    timestamp: str = ""
    context: JsonObject = Field(default_factory=dict)

    @cached_property
    def content(self) -> str:
        return self.model_dump_json(by_alias=True, exclude_unset=True)

    @model_validator(mode="after")
    def check_size(self) -> Self:
        if len(self.content) > INPUT_LIMIT:
            raise ValueError("A2UI 动作数据过长")
        return self


class ForwardedProps(ApiInput):
    user_action: UserAction | QuestionAnswer | None = None
    references: list[BusinessReference] = Field(default_factory=list[BusinessReference])
    a2ui_client_data_model: A2uiClientDataModel | None = Field(
        default=None, alias="a2uiClientDataModel"
    )
    canvas_revisions: dict[Identifier, PositiveId] = Field(default_factory=dict)
    continuing: StrictBool = Field(default=False, alias="continue")

    @model_validator(mode="after")
    def check_context(self) -> Self:
        if self.references and isinstance(self.user_action, QuestionAnswer):
            raise ValueError("提问答复只关联原问题，请另发消息附加业务对象")
        surfaces = self.a2ui_client_data_model.surfaces if self.a2ui_client_data_model else {}
        if surfaces.keys() != self.canvas_revisions.keys():
            raise ValueError("请为每份 Canvas 数据提供所见修订号")
        return self

    def input_context(self) -> JsonObject:
        if not self.a2ui_client_data_model:
            return {}
        return {
            "canvases": {
                key: {"revision": self.canvas_revisions[key], "data": data}
                for key, data in self.a2ui_client_data_model.surfaces.items()
            }
        }


class SteerInput(ApiInput):
    messages: list[UserMessage] = Field(default_factory=list[UserMessage], max_length=1)
    forwarded_props: ForwardedProps | None = None

    @model_validator(mode="after")
    def check_message(self) -> Self:
        props = self.forwarded_props
        if bool(self.messages) == bool(props and props.user_action) or (props and props.continuing):
            raise ValueError("追加内容须为一条消息或界面答复")
        return self


class StreamInput(RunAgentInput):
    run_id: Identifier
    messages: list[Message] = Field(max_length=1)
    forwarded_props: ForwardedProps | None = None

    @property
    def user_action(self) -> UserAction | QuestionAnswer | None:
        return self.forwarded_props.user_action if self.forwarded_props else None

    @property
    def user_message(self) -> UserMessage | None:
        message = self.messages[0] if self.messages else None
        return message if isinstance(message, UserMessage) else None

    @model_validator(mode="after")
    def check_trigger(self) -> Self:
        if self.messages and not self.user_message:
            raise ValueError("每次只接受一条新增用户消息")
        if self.resume and self.forwarded_props and self.forwarded_props.references:
            raise ValueError("中断答复只关联原调用，请另发消息附加业务对象")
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
    starts_turn: bool


def read_text(value: object) -> str:
    try:
        return USER_TEXT.validate_python(value)
    except ValidationError as exc:
        raise ApiError(
            AgentErrorCode.VALIDATION_FAILED, f"消息须为 1 至 {INPUT_LIMIT} 字的文本"
        ) from exc


def read_blocks(message: UserMessage) -> list[ContentBlock]:
    """Convert AG-UI inline media once, retaining the order of text and images."""
    assert isinstance(message.content, list)
    blocks: list[ContentBlock] = []
    text_size = 0
    for part in message.content:
        if isinstance(part, TextPart):
            text_size += len(part.text)
            blocks.append({"type": "text", "text": part.text})
        elif isinstance(part, ImagePart) and isinstance(part.source, DataSource):
            source = part.source
            try:
                with Image.open(BytesIO(b64decode(source.value, validate=True))) as image:
                    if (
                        not source.mime_type.startswith("image/")
                        or image.get_format_mimetype() != source.mime_type
                    ):
                        raise ValueError("图片媒体类型不匹配")
                    image.verify()
            except (ValueError, OSError, SyntaxError, Image.DecompressionBombError) as exc:
                raise ApiError(AgentErrorCode.VALIDATION_FAILED, "图片数据或媒体类型无效") from exc
            blocks.append({"type": "image", "mime_type": source.mime_type, "base64": source.value})
        else:
            raise ApiError(AgentErrorCode.VALIDATION_FAILED, "消息只支持文字和内嵌图片")
    if text_size > INPUT_LIMIT or not any(
        b["type"] == "image" or (b["type"] == "text" and b["text"].strip()) for b in blocks
    ):
        raise ApiError(
            AgentErrorCode.VALIDATION_FAILED, f"请发送图片或文字，文字合计不超过 {INPUT_LIMIT} 字"
        )
    return blocks


def read_answer(card: QuestionCard, value: object) -> Answer:
    try:
        answer = TypeAdapter(Answer).validate_python(value)
        card.check_answer(answer)
    except ValueError as exc:
        raise ApiError(AgentErrorCode.VALIDATION_FAILED, "答复与问题不匹配") from exc
    if isinstance(answer, str):
        return read_text(answer)
    if len(json.dumps(answer, ensure_ascii=False)) > INPUT_LIMIT:
        raise ApiError(AgentErrorCode.VALIDATION_FAILED, "答复过长")
    return answer


def input_metadata(context: AgentRuntimeContext, props: ForwardedProps | None) -> JsonObject:
    metadata: JsonObject = {
        "createdAt": datetime.now(UTC).isoformat(),
        "verified": context.verified,
    }
    if props:
        metadata.update(props.input_context())
        if props.references:
            metadata["references"] = [
                ref.model_dump(by_alias=True, exclude_none=True) for ref in props.references
            ]
    return metadata


def user_input(
    message: UserMessage | None,
    props: ForwardedProps | None,
    context: AgentRuntimeContext,
    *,
    steer: bool = False,
) -> HumanMessage:
    action = props.user_action if props else None
    run = context.run
    metadata: dict[str, JsonValue | Answer] = {**input_metadata(context, props)}
    if steer:
        metadata["steer"] = True
    message_id = f"user_{uuid4().hex}"
    if isinstance(action, QuestionAnswer):
        card = run.questions.get(action.question_id)
        if card is None:
            raise ApiError(AgentErrorCode.BUSINESS_CONFLICT, "问题不存在或已经答复")
        answer = read_answer(card, action.answer)
        metadata.update(questionId=action.question_id, answer=answer)
        text = "用户答复\n" + json.dumps(
            {
                "questionId": action.question_id,
                "questions": card.model_dump(by_alias=True)["questions"],
                "answer": answer,
            },
            ensure_ascii=False,
        )
        run.questions.pop(action.question_id)
    elif action:
        metadata["userAction"] = action.model_dump(by_alias=True, exclude_unset=True)
        text = "界面操作数据\n" + action.content
    else:
        assert message
        if isinstance(message.content, list):
            return HumanMessage(
                id=message_id, content_blocks=read_blocks(message), response_metadata=metadata
            )
        text = read_text(message.content)
    return HumanMessage(id=message_id, content=text, response_metadata=metadata)


def prepare_questions(
    pending: dict[str, Interrupt],
    entries: list[ResumeEntry],
) -> list[ResumeEntry]:
    ids = {item.interrupt_id for item in entries}
    if len(ids) != len(entries) or any(
        key not in pending or pending[key].value.get("type") != InterruptReason.ASK_USER
        for key in ids
    ):
        raise ApiError(AgentErrorCode.VALIDATION_FAILED, "提问中断编号重复或无效")
    replies: list[ResumeEntry] = []
    for entry in entries:
        question = QuestionCard.model_validate(
            pending[entry.interrupt_id].value["response_metadata"]["question"]
        )
        payload = None if entry.status == "cancelled" else read_answer(question, entry.payload)
        replies.append(
            ResumeEntry(interrupt_id=entry.interrupt_id, status="resolved", payload=payload)
        )
    return replies


def prepare_approval(entry: ResumeEntry, run: RunState, call_id: str) -> ResumeEntry:
    try:
        decision = ApprovalReply.model_validate(entry.payload).type
    except ValidationError as exc:
        raise ApiError(AgentErrorCode.VALIDATION_FAILED, "审批仅接受 approve 或 reject") from exc
    if entry.status != "resolved":
        raise ApiError(AgentErrorCode.VALIDATION_FAILED, "审批答复的状态须为 resolved")
    run.approvals[call_id] = decision
    return ResumeEntry(
        interrupt_id=entry.interrupt_id, status="resolved", payload={"type": decision.value}
    )


def prepare_input(
    body: StreamInput,
    context: AgentRuntimeContext,
    snapshot: StateSnapshot,
    queued: list[PendingInput],
) -> PreparedRun:
    props = body.forwarded_props
    run = context.run
    run.surface_ids |= {
        m.response_metadata["surfaceId"]
        for m in snapshot.values.get("messages", [])
        if "surfaceId" in m.response_metadata
    }
    run.questions = unanswered_questions(snapshot.values.get("messages", []))
    run.preceding_inputs = len(queued)
    for _, message in queued:
        if question_id := message.response_metadata.get("questionId"):
            run.questions.pop(question_id, None)
    pending = {item.id: item for item in snapshot.interrupts}
    resume = body.resume
    latest = None
    if pending and not resume:
        raise ApiError(
            AgentErrorCode.INTERRUPT_PENDING,
            "请先处理待答问题和工具确认，或停止本次运行",
        )
    if resume:
        raw = pending.get(resume[0].interrupt_id)
        if not raw:
            raise ApiError(AgentErrorCode.BUSINESS_CONFLICT, "没有对应的待答中断")
        # LangGraph can re-enter sibling calls on a partial resume. Their original
        # interrupts still require a decision even if the account setting changed.
        run.approvals = {
            item.value["tool_call_id"]: None
            for item in pending.values()
            if item.value["type"] == InterruptReason.TOOL_APPROVAL
        }
        if raw.value["type"] == InterruptReason.ASK_USER:
            resume = prepare_questions(pending, resume)
        elif len(resume) == 1:
            resume = [prepare_approval(resume[0], run, raw.value["tool_call_id"])]
        else:
            raise ApiError(AgentErrorCode.VALIDATION_FAILED, "每次只接受一条审批回复")
    if resume or (props and props.continuing):
        if not snapshot.values.get("messages"):
            raise ApiError(AgentErrorCode.VALIDATION_FAILED, "当前会话没有可继续的内容")
        control = "resume" if resume else "continue"
        run.initial = HumanMessage(
            id=f"{control}_{uuid4().hex}",
            content="用户已答复本次交互。"
            if resume
            else "用户点击了继续。结合已有结果和本次输入判断下一步。",
            response_metadata={**input_metadata(context, props), "control": control},
        )
    else:
        message = user_input(body.user_message, props, context)
        run.initial = message
        assert message.id
        latest = UserMessage(
            id=message.id, content=body.user_message.content if body.user_message else message.text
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
        starts_turn=latest is not None and not isinstance(body.user_action, QuestionAnswer),
    )
