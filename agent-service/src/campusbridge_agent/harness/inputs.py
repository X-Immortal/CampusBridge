import json
from base64 import b64decode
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
from langgraph.types import StateSnapshot
from PIL import Image
from pydantic import (
    Field,
    StrictBool,
    StringConstraints,
    TypeAdapter,
    ValidationError,
    model_validator,
)

from campusbridge_agent.errors import AgentErrorCode, ApiError
from campusbridge_agent.harness.state import (
    ApprovalDecision,
    ApprovalReply,
    ApprovalResume,
    can_continue,
    snapshot_messages,
)
from campusbridge_agent.messages import (
    ANSWER,
    Answer,
    ApprovalRequest,
    CanvasContext,
    InterruptValue,
    MessageMetadata,
    QuestionCard,
    interrupt_value,
    turn_start,
)
from campusbridge_agent.runtime import AgentRuntimeContext, PreparedRun, RunState
from campusbridge_agent.schemas import (
    INPUT_LIMIT,
    ApiInput,
    Identifier,
    JsonObject,
    PositiveVersion,
    ResourceId,
)

USER_TEXT = TypeAdapter(
    Annotated[str, StringConstraints(strict=True, max_length=INPUT_LIMIT, pattern=r"\S")]
)


class UserAction(A2uiClientAction):
    """Clients may omit the action timestamp and empty context."""

    surface_id: ResourceId = Field(alias="surfaceId")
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
    user_action: UserAction | None = None
    a2ui_client_data_model: A2uiClientDataModel | None = Field(
        default=None, alias="a2uiClientDataModel"
    )
    canvas_revisions: dict[ResourceId, PositiveVersion] = Field(default_factory=dict, max_length=1)
    continuing: StrictBool = Field(default=False, alias="continue")

    @model_validator(mode="after")
    def check_context(self) -> Self:
        surfaces = self.a2ui_client_data_model.surfaces if self.a2ui_client_data_model else {}
        if surfaces.keys() != self.canvas_revisions.keys():
            raise ValueError("请为每份 Canvas 数据提供所见修订号")
        return self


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
    thread_id: ResourceId
    run_id: Identifier
    messages: list[Message] = Field(max_length=1)
    forwarded_props: ForwardedProps | None = None

    @property
    def user_action(self) -> UserAction | None:
        return self.forwarded_props.user_action if self.forwarded_props else None

    @property
    def user_message(self) -> UserMessage | None:
        message = self.messages[0] if self.messages else None
        return message if isinstance(message, UserMessage) else None

    @model_validator(mode="after")
    def check_trigger(self) -> Self:
        if self.messages and not self.user_message:
            raise ValueError("每次只接受一条新增用户消息")
        if self.resume and self.forwarded_props and self.forwarded_props.model_fields_set:
            raise ValueError("中断答复请只提交 resume，沿用本轮上下文")
        sources = (
            bool(self.resume),
            self.user_message is not None,
            self.user_action is not None,
            bool(self.forwarded_props and self.forwarded_props.continuing),
        )
        if sum(sources) != 1:
            raise ValueError("每次请求须提供消息、界面操作、继续或中断恢复中的一种")
        return self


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
        answer = ANSWER.validate_python(value)
        card.check_answer(answer)
    except ValueError as exc:
        raise ApiError(AgentErrorCode.VALIDATION_FAILED, "答复与问题不匹配") from exc
    if isinstance(answer, str):
        return read_text(answer)
    if len(json.dumps(answer, ensure_ascii=False)) > INPUT_LIMIT:
        raise ApiError(AgentErrorCode.VALIDATION_FAILED, "答复过长")
    return answer


def input_metadata(context: AgentRuntimeContext, props: ForwardedProps | None) -> MessageMetadata:
    metadata = MessageMetadata(created_at=datetime.now(UTC).isoformat(), verified=context.verified)
    if props:
        if props.a2ui_client_data_model:
            metadata.canvases = {
                key: CanvasContext(revision=props.canvas_revisions[key], data=data)
                for key, data in props.a2ui_client_data_model.surfaces.items()
            }
    return metadata


def user_input(
    message: UserMessage | None,
    props: ForwardedProps | None,
    context: AgentRuntimeContext,
    *,
    steer: bool = False,
) -> HumanMessage:
    action = props.user_action if props else None
    metadata = input_metadata(context, props)
    if steer:
        metadata.steer = True
    message_id = f"user_{uuid4().hex}"
    if action:
        metadata.user_action = action.model_dump(by_alias=True, exclude_unset=True)
        text = "界面操作数据\n" + action.content
    else:
        assert message
        if isinstance(message.content, list):
            return HumanMessage(
                id=message_id,
                content_blocks=read_blocks(message),
                response_metadata=metadata.wire(),
            )
        text = read_text(message.content)
    return HumanMessage(id=message_id, content=text, response_metadata=metadata.wire())


def prepare_questions(
    pending: dict[str, InterruptValue],
    entries: list[ResumeEntry],
) -> list[ResumeEntry]:
    ids = {item.interrupt_id for item in entries}
    replies: list[ResumeEntry] = []
    for entry in entries:
        request = pending.get(entry.interrupt_id)
        if len(ids) != len(entries) or not request or request["type"] != "ask_user":
            raise ApiError(AgentErrorCode.VALIDATION_FAILED, "提问中断编号重复或无效")
        question = request["response_metadata"]["question"]
        payload = None if entry.status == "cancelled" else read_answer(question, entry.payload)
        replies.append(
            ResumeEntry(interrupt_id=entry.interrupt_id, status="resolved", payload=payload)
        )
    return replies


def read_decision(entry: ResumeEntry) -> ApprovalDecision:
    try:
        decision = ApprovalReply.model_validate(entry.payload).type
    except ValidationError as exc:
        raise ApiError(AgentErrorCode.VALIDATION_FAILED, "审批仅接受 approve 或 reject") from exc
    if entry.status != "resolved":
        raise ApiError(AgentErrorCode.VALIDATION_FAILED, "审批答复的状态须为 resolved")
    return decision


def resume_approval(
    run: RunState, interrupt_id: str, request: ApprovalRequest, decision: ApprovalDecision
) -> ResumeEntry:
    approval = ApprovalResume(type=decision, target=request.get("target"))
    run.approvals[request["tool_call_id"]] = approval
    return ResumeEntry(interrupt_id=interrupt_id, status="resolved", payload=approval.wire())


def prepare_input(
    body: StreamInput,
    context: AgentRuntimeContext,
    snapshot: StateSnapshot,
    *,
    has_queued_input: bool,
) -> tuple[PreparedRun, HumanMessage | None]:
    props = body.forwarded_props
    run = context.run
    resume = body.resume
    latest = None
    message = None
    if snapshot.interrupts or resume:
        pending = {item.id: interrupt_value(item) for item in snapshot.interrupts}
        # LangGraph can re-enter siblings on a partial resume, even if settings changed.
        run.resuming = {pending[item.id]["tool_call_id"]: item for item in snapshot.interrupts}
        if body.user_message:
            message = user_input(body.user_message, props, context, steer=True)
            # Resolve every pending call before the next model step reads the new message.
            resume = [
                ResumeEntry(interrupt_id=key, status="resolved", payload=None)
                if request["type"] == "ask_user"
                else resume_approval(run, key, request, ApprovalDecision.REJECT)
                for key, request in pending.items()
            ]
        elif resume:
            entry = resume[0]
            raw = pending.get(entry.interrupt_id)
            if not raw:
                raise ApiError(AgentErrorCode.BUSINESS_CONFLICT, "没有对应的待答中断")
            if raw["type"] == "ask_user":
                resume = prepare_questions(pending, resume)
            elif len(resume) == 1:
                resume = [resume_approval(run, entry.interrupt_id, raw, read_decision(entry))]
            else:
                raise ApiError(AgentErrorCode.VALIDATION_FAILED, "每次只接受一条审批回复")
        else:
            raise ApiError(
                AgentErrorCode.INTERRUPT_PENDING, "请先处理待答问题和工具确认，或停止本次运行"
            )
    elif props and props.continuing:
        if not can_continue(snapshot, has_queued_input=has_queued_input):
            raise ApiError(AgentErrorCode.BUSINESS_CONFLICT, "当前会话没有可继续的内容")
        metadata = input_metadata(context, props)
        metadata.control = "continue"
        message = HumanMessage(
            id=f"continue_{uuid4().hex}",
            content="用户点击了继续。结合已有结果和本次输入判断下一步。",
            response_metadata=metadata.wire(),
        )
    else:
        message = user_input(body.user_message, props, context)
        assert message.id
        latest = UserMessage(
            id=message.id, content=body.user_message.content if body.user_message else message.text
        )

    if resume:
        run.turn_started_at = next(
            (start for m in reversed(snapshot_messages(snapshot)) if (start := turn_start(m))), None
        )
    else:
        assert message is not None
        run.turn_started_at = turn_start(message)
    prepared = PreparedRun(
        input=RunAgentInput(
            thread_id=body.thread_id,
            run_id=body.run_id,
            messages=[latest] if latest else [],
            protocol_version="1.0",
            resume=resume,
        ),
        context=context,
        starts_turn=latest is not None,
    )
    return prepared, message
