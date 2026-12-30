import json
from datetime import timedelta
from typing import Annotated, Literal

from ag_ui.core import ImagePart, TextPart
from ag_ui_langgraph.utils import convert_langchain_multimodal_to_agui
from langchain_core.messages import AIMessage, BaseMessage, HumanMessage, ToolMessage
from langgraph.types import StateSnapshot
from pydantic import Field, JsonValue

from campusbridge_agent.canvas.service import Canvas
from campusbridge_agent.harness.state import (
    ApprovalDecision,
    ApprovalDetail,
)
from campusbridge_agent.memory.threads import ThreadView
from campusbridge_agent.schemas import ApiModel, BusinessReference, JsonObject
from campusbridge_agent.skills.catalog import FILE_TOOLS
from campusbridge_agent.ui.interrupts import Interrupts, PendingInterrupt
from campusbridge_agent.ui.operations import Operation, Operations
from campusbridge_agent.ui.questions import QuestionCard
from campusbridge_agent.ui.receipts import tool_receipt


class TimelineItem(ApiModel):
    item_id: str
    created_at: str

    @property
    def cursor(self) -> str:
        return f"{self.created_at}|{self.item_id}"


class QuestionItem(TimelineItem):
    kind: Literal["question"] = "question"
    question: QuestionCard
    status: Literal["pending", "answered", "cancelled"]
    reply_id: str | None = None


class ConversationItem(TimelineItem):
    references: list[BusinessReference] = Field(
        default_factory=list, exclude_if=lambda refs: not refs
    )
    question_id: str | None = Field(default=None, exclude_if=lambda value: value is None)


class MessageItem(ConversationItem):
    kind: Literal["message"]
    role: Literal["user", "assistant"]
    content: str | list[TextPart | ImagePart]


class FormReply(ConversationItem):
    kind: Literal["form_reply"]
    role: Literal["user"]
    payload: JsonValue


class SurfaceItem(TimelineItem):
    kind: Literal["surface"]
    surface_id: str
    operations: list[Operation]


class ToolCallItem(TimelineItem):
    kind: Literal["tool_call"]
    tool_call_id: str
    name: str
    arguments: JsonObject


class ToolResultItem(TimelineItem):
    kind: Literal["tool_result"]
    tool_call_id: str
    status: Literal["success", "error"]
    content: str


class DecisionItem(TimelineItem):
    kind: Literal["decision"]
    tool_call_id: str
    approval: ApprovalDetail
    decision: ApprovalDecision


type HistoryItem = (
    MessageItem
    | FormReply
    | DecisionItem
    | QuestionItem
    | SurfaceItem
    | ToolCallItem
    | ToolResultItem
)


class ThreadDetail(ThreadView):
    timeline: list[Annotated[HistoryItem, Field(discriminator="kind")]]
    canvases: list[Canvas]
    has_more: bool
    next_before: str | None
    pending_interrupts: list[PendingInterrupt]


def conversation_item(
    message: BaseMessage, created_at: str
) -> MessageItem | FormReply | DecisionItem | None:
    if isinstance(message, ToolMessage) and (panel := message.response_metadata.get("approval")):
        return DecisionItem(
            item_id=f"decision:{message.id}",
            kind="decision",
            created_at=created_at,
            tool_call_id=message.tool_call_id,
            approval=ApprovalDetail.model_validate(panel),
            decision=message.response_metadata["decision"],
        )
    metadata = message.response_metadata
    if metadata.get("control"):
        return None
    reply = metadata.get("userAction", metadata.get("answer"))
    if isinstance(message, ToolMessage) and metadata.get("userReply"):
        reply = json.loads(message.text)
    if reply is not None:
        if not isinstance(reply, str):
            return FormReply(
                item_id=f"form_reply:{message.id}",
                kind="form_reply",
                created_at=created_at,
                role="user",
                payload=reply,
                references=metadata.get("references", []),
                question_id=metadata.get("questionId"),
            )
        text = reply
    elif isinstance(message, HumanMessage) and isinstance(message.content, list):
        # The history API excludes unset fields. Keep AG-UI's default discriminators on the wire.
        text = [
            part.model_copy(update={"type": part.type})
            for part in convert_langchain_multimodal_to_agui(message.content)
            if isinstance(part, (ImagePart, TextPart))
        ]
    elif isinstance(message, (HumanMessage, AIMessage)):
        text = message.text
    else:
        return None
    if not text:
        return None
    return MessageItem(
        item_id=f"message:{message.id}",
        kind="message",
        created_at=created_at,
        role="assistant" if isinstance(message, AIMessage) else "user",
        content=text,
        question_id=metadata.get("questionId"),
        references=metadata.get("references", []),
    )


def thread_detail(
    snapshot: StateSnapshot,
    thread: ThreadView,
    before: str | None,
    limit: int,
    business_tools: frozenset[str],
    canvases: list[Canvas],
) -> ThreadDetail:
    visible_tools = business_tools.union(FILE_TOOLS)
    values = snapshot.values
    items: list[HistoryItem] = []
    cards: dict[str, QuestionCard] = {}
    replies: dict[str, str | None] = {}
    messages = values.get("messages", [])
    recorded = {m.id for m in messages}
    pending = [m for m in thread.pending_inputs if m.id not in recorded]
    for index, message in enumerate([*messages, *pending]):
        created_at = message.response_metadata.get("createdAt")
        if created_at is None:
            created_at = (thread.created_at + timedelta(microseconds=index)).isoformat()
        if isinstance(message, AIMessage):
            for call in message.tool_calls:
                if call["name"] in visible_tools and call["id"]:
                    items.append(
                        ToolCallItem(
                            item_id=f"call:{message.id}:{call['id']}",
                            kind="tool_call",
                            created_at=created_at,
                            tool_call_id=call["id"],
                            name=call["name"],
                            arguments=call["args"],
                        )
                    )
        if isinstance(message, ToolMessage) and message.name in visible_tools:
            items.append(
                ToolResultItem(
                    item_id=f"result:{message.id}",
                    kind="tool_result",
                    created_at=created_at,
                    tool_call_id=message.tool_call_id,
                    status=message.status,
                    content=tool_receipt(message),
                )
            )
        if isinstance(message, ToolMessage) and (key := message.response_metadata.get("surfaceId")):
            if message.artifact:
                items.append(
                    SurfaceItem(
                        item_id=f"surface:{key}",
                        kind="surface",
                        created_at=created_at,
                        surface_id=key,
                        operations=Operations.validate_python(message.artifact),
                    )
                )
        if card := message.response_metadata.get("question"):
            cards[card["questionId"]] = QuestionCard.model_validate(card)
        item = conversation_item(message, created_at)
        if key := message.response_metadata.get("questionId"):
            replies[key] = item.item_id if item else None
        if item:
            items.append(item)

    screen = Interrupts.from_checkpoint(snapshot)
    for info in screen.interrupts.values():
        if info.question:
            cards[info.question.question_id] = info.question
    for question_id, question in cards.items():
        reply_id = replies.get(question_id)
        items.append(
            QuestionItem(
                kind="question",
                item_id=f"question:{question_id}",
                created_at=question.created_at,
                question=question,
                reply_id=reply_id,
                status="answered"
                if reply_id
                else "cancelled"
                if question_id in replies
                else "pending",
            )
        )
    items.sort(key=lambda item: item.cursor)
    if before:
        items = [item for item in items if item.cursor < before]
    page = items[-limit:]
    more = len(items) > limit
    return ThreadDetail(
        **thread.model_dump(),
        pending_interrupts=list(screen.interrupts.values()),
        canvases=canvases,
        timeline=page,
        has_more=more,
        next_before=page[0].cursor if more else None,
    )
