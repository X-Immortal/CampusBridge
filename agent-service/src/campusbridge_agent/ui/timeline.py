import re
from collections.abc import Iterator, Sequence
from enum import StrEnum
from itertools import chain
from typing import Annotated, Literal, cast

from ag_ui.core import ImagePart, TextPart
from ag_ui_langgraph.utils import convert_langchain_multimodal_to_agui  # pyright: ignore[reportMissingTypeStubs]
from langchain_core.messages import AIMessage, BaseMessage, HumanMessage, ToolMessage
from langgraph.types import StateSnapshot
from pydantic import Field, JsonValue

from campusbridge_agent.canvas.service import Canvas
from campusbridge_agent.harness.state import (
    ApprovalDecision,
    ApprovalDetail,
    ExecutionState,
    can_continue,
    snapshot_messages,
)
from campusbridge_agent.messages import (
    MessageMetadata,
    QuestionCard,
    interrupt_value,
    turn_start,
)
from campusbridge_agent.schemas import ApiModel, JsonObject, ToolStatus
from campusbridge_agent.threads import PendingInput, ThreadView
from campusbridge_agent.ui.interrupts import PendingInterrupt, describe_interrupt
from campusbridge_agent.ui.operations import Operation, Operations
from campusbridge_agent.ui.receipts import tool_arguments, tool_receipt
from campusbridge_agent.ui.replies import ReplyText


class TimelineItem(ApiModel):
    item_id: str
    turn_started_at: str | None = Field(default=None, exclude_if=lambda value: value is None)
    created_at: str | None = Field(default=None, exclude_if=lambda value: value is None)


class QuestionStatus(StrEnum):
    PENDING = "pending"
    ANSWERED = "answered"
    CANCELLED = "cancelled"


class QuestionItem(TimelineItem):
    kind: Literal["question"] = "question"
    question: QuestionCard
    status: QuestionStatus
    reply_id: str | None = None


class ConversationItem(TimelineItem):
    question_id: str | None = Field(default=None, exclude_if=lambda value: value is None)


class MessageItem(ConversationItem):
    duration_ms: int | None = Field(default=None, ge=0, exclude_if=lambda value: value is None)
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
    status: ToolStatus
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
    execution_state: ExecutionState
    turn_started_at: str | None = Field(default=None, exclude_if=lambda value: value is None)
    is_initiator: bool
    can_continue: bool
    timeline: list[Annotated[HistoryItem, Field(discriminator="kind")]]
    referenced_surfaces: list[SurfaceItem] = Field(
        default_factory=list[SurfaceItem], exclude_if=lambda items: not items
    )
    canvases: list[Canvas]
    has_more: bool
    next_before: str | None
    pending_interrupts: list[PendingInterrupt]


def conversation_item(
    message: BaseMessage, metadata: MessageMetadata
) -> MessageItem | FormReply | DecisionItem | None:
    created_at = metadata.created_at
    if isinstance(message, ToolMessage) and metadata.approval:
        assert metadata.decision
        return DecisionItem(
            item_id=f"decision:{message.id}",
            kind="decision",
            created_at=created_at,
            tool_call_id=message.tool_call_id,
            approval=metadata.approval,
            decision=metadata.decision,
        )
    if metadata.control:
        return None
    reply = metadata.user_action if metadata.user_action is not None else metadata.reply(message)
    if reply is not None:
        if not isinstance(reply, str):
            return FormReply(
                item_id=f"form_reply:{message.id}",
                kind="form_reply",
                created_at=created_at,
                role="user",
                # Answer dictionaries hold JSON strings and string lists. Dict values are invariant.
                payload=cast(JsonObject, reply),
                question_id=metadata.question_id,
            )
        text = reply
    elif isinstance(message, HumanMessage) and isinstance(message.content, list):
        # The history API excludes unset fields. Keep AG-UI's default discriminators on the wire.
        text = [
            part.model_copy(update={"type": part.type})
            for part in convert_langchain_multimodal_to_agui(message.content)
            if isinstance(part, (ImagePart, TextPart))
        ]
    elif isinstance(message, HumanMessage):
        text = message.text
    else:
        return None
    if not text:
        return None
    return MessageItem(
        item_id=f"message:{message.id}",
        kind="message",
        created_at=created_at,
        role="user",
        content=text,
        question_id=metadata.question_id,
    )


def history_backwards(
    messages: Sequence[BaseMessage],
    cards: dict[str, QuestionCard],
) -> Iterator[HistoryItem]:
    """Read towards older pages, encountering each reply before its question."""
    replies: dict[str, str | None] = {}
    # Look back only as far as the first input of the turn containing this page.
    starts = (
        (i, start) for i in reversed(range(len(messages))) if (start := turn_start(messages[i]))
    )
    first, started_at = next(starts, (-1, None))
    for index in reversed(range(len(messages))):
        if index < first:
            first, started_at = next(starts, (-1, None))
        message = messages[index]
        metadata = MessageMetadata.of(message)
        created_at = metadata.created_at
        item = conversation_item(message, metadata)
        if question_id := metadata.question_id:
            replies[question_id] = item.item_id if item else None

        if isinstance(message, ToolMessage):
            if metadata.question:
                cards[message.tool_call_id] = metadata.question
            if metadata.decision != ApprovalDecision.REJECT:
                yield ToolResultItem(
                    item_id=f"result:{message.id}",
                    kind="tool_result",
                    turn_started_at=started_at,
                    created_at=created_at,
                    tool_call_id=message.tool_call_id,
                    status=ToolStatus(message.status),
                    content=tool_receipt(message),
                )
            if (key := metadata.surface_id) and message.artifact:
                yield SurfaceItem(
                    item_id=f"surface:{key}",
                    kind="surface",
                    turn_started_at=started_at,
                    created_at=created_at,
                    surface_id=key,
                    operations=Operations.validate_python(message.artifact),
                )

        if isinstance(message, AIMessage):
            for call in reversed(message.tool_calls):
                if not (call_id := call["id"]):
                    continue
                if question := cards.pop(call_id, None):
                    question_id = question.question_id
                    reply_id = replies.get(question_id)
                    yield QuestionItem(
                        kind="question",
                        turn_started_at=started_at,
                        item_id=f"question:{question_id}",
                        created_at=question.created_at,
                        question=question,
                        reply_id=reply_id,
                        status=QuestionStatus.ANSWERED
                        if reply_id
                        else QuestionStatus.CANCELLED
                        if question_id in replies
                        else QuestionStatus.PENDING,
                    )
                yield ToolCallItem(
                    item_id=f"call:{message.id}:{call_id}",
                    kind="tool_call",
                    turn_started_at=started_at,
                    created_at=created_at,
                    tool_call_id=call_id,
                    name=call["name"],
                    arguments=tool_arguments(call["name"], call["args"]),
                )
            reply = ReplyText.from_message(message)
            for part in reversed(reply.parts):
                yield MessageItem(
                    item_id=f"message:{part.message_id}",
                    kind="message",
                    created_at=created_at,
                    turn_started_at=started_at,
                    role="assistant",
                    content=part.text,
                    duration_ms=metadata.duration_ms if part.message_id == reply.last_id else None,
                )
        if item:
            item.turn_started_at = started_at
            yield item


def referenced_surfaces(page: list[HistoryItem], older: Iterator[HistoryItem]) -> list[SurfaceItem]:
    """Resolve off-page snapshots without moving the pagination cursor."""
    missing: set[str] = set()
    for item in page:
        if (
            isinstance(item, MessageItem)
            and item.role == "assistant"
            and isinstance(item.content, str)
        ):
            missing.update(re.findall(r"\]\(cb://surface/([A-Za-z0-9_-]{1,80})\)", item.content))
        elif (
            isinstance(item, FormReply) and not item.question_id and isinstance(item.payload, dict)
        ):
            key = item.payload.get("surfaceId")
            if isinstance(key, str):
                missing.add(key)
    missing.difference_update(item.surface_id for item in page if isinstance(item, SurfaceItem))
    found: list[SurfaceItem] = []
    if not missing:
        return found
    for item in older:
        if isinstance(item, SurfaceItem) and item.surface_id in missing:
            found.append(item)
            missing.remove(item.surface_id)
            if not missing:
                break
    return found


def thread_detail(
    snapshot: StateSnapshot,
    thread: ThreadView,
    before: str | None,
    limit: int,
    canvases: list[Canvas],
    queued: list[PendingInput],
    execution_state: ExecutionState,
    is_initiator: bool,
) -> ThreadDetail:
    messages = snapshot_messages(snapshot)
    if queued:
        messages = [*messages, *(row.message for row in queued)]
    pending: list[PendingInterrupt] = []
    cards: dict[str, QuestionCard] = {}
    if execution_state == ExecutionState.WAITING:
        for raw in snapshot.interrupts:
            value = interrupt_value(raw)
            info = describe_interrupt(raw.id, value)
            pending.append(info)
            if info.question:
                cards[value["tool_call_id"]] = info.question
    started_at = None
    if execution_state != ExecutionState.IDLE:
        started_at = next((start for m in reversed(messages) if (start := turn_start(m))), None)
    page: list[HistoryItem] = []
    extra: list[SurfaceItem] = []
    more = False
    history = history_backwards(messages, cards)
    for item in history:
        if before is not None:
            if item.item_id == before:
                before = None
            continue
        if len(page) == limit:
            more = True
            extra = referenced_surfaces(page, chain((item,), history))
            break
        page.append(item)
    page.reverse()
    return ThreadDetail(
        **thread.model_dump(),
        execution_state=execution_state,
        turn_started_at=started_at,
        is_initiator=is_initiator,
        can_continue=execution_state == ExecutionState.IDLE
        and can_continue(snapshot, has_queued_input=bool(queued)),
        pending_interrupts=pending,
        canvases=canvases,
        timeline=page,
        referenced_surfaces=extra,
        has_more=more,
        next_before=page[0].item_id if more else None,
    )
