"""Application data attached to LangChain messages and question interrupts."""

from collections.abc import Iterator
from datetime import UTC, datetime
from enum import StrEnum
from typing import Annotated, Any, Literal, Self

from langchain.agents.middleware.human_in_the_loop import ToolApprovalRequest
from langchain_core.messages import BaseMessage, HumanMessage, ToolMessage
from langgraph.types import Interrupt
from pydantic import Field, StrictBool, StringConstraints, TypeAdapter, model_validator
from typing_extensions import TypedDict

from campusbridge_agent.harness.state import ApprovalDecision, ApprovalDetail
from campusbridge_agent.schemas import ApiInput, ApiModel, Identifier, JsonObject

type Answer = str | dict[str, str | list[str]]
type AssistantPhase = Literal["commentary", "final_answer"]
type MessageContent = str | list[str | dict[Any, Any]]


def text_blocks(content: MessageContent) -> Iterator[tuple[AssistantPhase | None, str]]:
    """Read visible text and native phase markers, including empty streaming markers."""
    if isinstance(content, str):
        yield None, content
        return
    for block in content:
        if isinstance(block, str):
            yield None, block
        elif block.get("type") == "text":
            phase = block.get("phase")
            yield phase if phase in ("commentary", "final_answer") else None, block.get("text", "")


class QuestionMode(StrEnum):
    SYNC = "sync"
    ASYNC = "async"


Option = Annotated[str, StringConstraints(min_length=1, max_length=200, strip_whitespace=True)]


class Question(ApiInput):
    id: Identifier
    prompt: str = Field(min_length=1, max_length=500, pattern=r"\S")
    options: list[Option] = Field(default_factory=list, max_length=20)
    multiple: StrictBool = False
    allow_free_text: StrictBool = True

    @model_validator(mode="after")
    def validate_options(self) -> Self:
        if not self.options and not self.allow_free_text:
            raise ValueError("请提供选项或允许填写")
        if len(set(self.options)) != len(self.options):
            raise ValueError("问题选项重复")
        return self


Questions = Annotated[list[Question], Field(min_length=1, max_length=10)]


class QuestionCard(ApiModel):
    question_id: Identifier
    mode: QuestionMode
    questions: Questions
    created_at: str

    def check_answer(self, answer: Answer) -> None:
        if isinstance(answer, str):
            if not answer.strip():
                raise ValueError("请填写答复")
            return
        questions = {q.id: q for q in self.questions}
        if not answer or not answer.keys() <= questions.keys():
            raise ValueError("请按原问题编号填写答复")
        for key, value in answer.items():
            q = questions[key]
            if isinstance(value, list) != q.multiple:
                raise ValueError("请按原问题的单选或多选格式填写")
            values = value if isinstance(value, list) else [value]
            if not values or len(set(values)) != len(values) or any(not v.strip() for v in values):
                raise ValueError("答复为空或重复")
            if not q.allow_free_text and set(values) - set(q.options):
                raise ValueError("请使用原问题提供的选项")


class QuestionAnswer(ApiInput):
    name: Literal["answer"]
    question_id: Identifier
    answer: Answer


ANSWER = TypeAdapter(Answer)


class CanvasContext(ApiModel):
    revision: int
    data: JsonObject


class MessageContext(ApiModel):
    """Context shown to the model alongside a user message."""

    created_at: str | None = None
    verified: bool | None = None
    canvases: dict[str, CanvasContext] | None = None

    @classmethod
    def of(cls, message: BaseMessage) -> Self:
        return cls.model_validate(message.response_metadata, by_alias=True, by_name=False)

    def wire(self) -> JsonObject:
        return self.model_dump(mode="json", by_alias=True, exclude_none=True)


def turn_start(message: BaseMessage) -> str | None:
    """Only a new request or Continue starts a clock. Steer and Resume share it."""
    if not isinstance(message, HumanMessage):
        return None
    metadata = MessageMetadata.of(message)
    if metadata.steer or metadata.control == "memory":
        return None
    return metadata.created_at


class MessageMetadata(MessageContext):
    """Application fields stored alongside provider metadata."""

    control: Literal["continue", "memory"] | None = None
    steer: bool | None = None
    duration_ms: int | None = None
    user_action: JsonObject | None = None
    question: QuestionCard | None = None
    question_id: str | None = None
    answer: Answer | None = None
    user_reply: bool | None = None
    approval: ApprovalDetail | None = None
    decision: ApprovalDecision | None = None
    surface_id: str | None = None

    def timestamped(self) -> JsonObject:
        self.created_at = datetime.now(UTC).isoformat()
        return self.wire()

    def reply(self, message: BaseMessage) -> Answer | None:
        """Synchronous answers use tool content, asynchronous ones use user metadata."""
        if isinstance(message, ToolMessage) and self.user_reply:
            return ANSWER.validate_json(message.text)
        return self.answer


class QuestionMetadata(TypedDict):
    question: QuestionCard
    questionId: str


class AskUserRequest(TypedDict):
    type: Literal["ask_user"]
    tool_call_id: str
    response_metadata: QuestionMetadata


type InterruptValue = AskUserRequest | ToolApprovalRequest
INTERRUPT_VALUE = TypeAdapter(Annotated[InterruptValue, Field(discriminator="type")])


def interrupt_value(raw: Interrupt) -> InterruptValue:
    return INTERRUPT_VALUE.validate_python(raw.value)
