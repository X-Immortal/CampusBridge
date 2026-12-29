import json
from datetime import timedelta
from typing import Annotated, Literal

from langchain_core.messages import AIMessage, BaseMessage, HumanMessage, ToolMessage
from langgraph.types import StateSnapshot
from pydantic import Field, JsonValue

from campusbridge_agent.harness.state import (
    ApprovalDecision,
    ApprovalDetail,
    TaskContextView,
    public_task,
)
from campusbridge_agent.memory.threads import ThreadView
from campusbridge_agent.schemas import ApiModel
from campusbridge_agent.ui.canvas import CanvasDetail
from campusbridge_agent.ui.interrupts import Interrupts, PendingInterrupt
from campusbridge_agent.ui.operations import Operation, Operations
from campusbridge_agent.ui.questions import QuestionCard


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


class MessageItem(TimelineItem):
    question_id: str | None = Field(default=None, exclude_if=lambda value: value is None)
    kind: Literal["message"]
    role: Literal["user", "assistant"]
    content: str


class FormReply(TimelineItem):
    question_id: str | None = Field(default=None, exclude_if=lambda value: value is None)
    kind: Literal["form_reply"]
    role: Literal["user"]
    payload: JsonValue


class SurfaceItem(TimelineItem):
    kind: Literal["surface"]
    surface_id: str
    operations: list[Operation]


class DecisionItem(TimelineItem):
    kind: Literal["decision"]
    approval: ApprovalDetail
    decision: ApprovalDecision


class ThreadDetail(ThreadView):
    timeline: list[
        Annotated[
            MessageItem | FormReply | DecisionItem | QuestionItem | SurfaceItem,
            Field(discriminator="kind"),
        ]
    ]
    canvases: list[CanvasDetail]
    has_more: bool
    next_before: str | None
    active_draft_version: int | None
    active_task_context: TaskContextView | None
    pending_approval: ApprovalDetail | None
    pending_interrupt: PendingInterrupt | None
    pending_interrupts: list[PendingInterrupt]


def conversation_item(
    message: BaseMessage, created_at: str
) -> MessageItem | FormReply | DecisionItem | None:
    if isinstance(message, ToolMessage) and (panel := message.response_metadata.get("approval")):
        return DecisionItem(
            item_id=f"decision:{message.id}",
            kind="decision",
            created_at=created_at,
            approval=ApprovalDetail.model_validate(panel),
            decision=message.response_metadata["decision"],
        )
    metadata = message.response_metadata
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
                question_id=metadata.get("questionId"),
            )
        text = reply
    elif isinstance(message, (HumanMessage, AIMessage)) and not message.response_metadata.get(
        "internalUserAction"
    ):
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
    )


def thread_detail(
    snapshot: StateSnapshot, thread: ThreadView, before: str | None, limit: int
) -> ThreadDetail:
    values = snapshot.values
    items: list[MessageItem | FormReply | DecisionItem | QuestionItem | SurfaceItem] = []
    cards: dict[str, QuestionCard] = {}
    replies: dict[str, str | None] = {}
    messages = values.get("messages", [])
    recorded = {m.id for m in messages}
    pending = [m for m in thread.pending_inputs if m.id not in recorded]
    for index, message in enumerate([*messages, *pending]):
        created_at = message.response_metadata.get("createdAt")
        if created_at is None:
            created_at = (thread.created_at + timedelta(microseconds=index)).isoformat()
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
        **thread.model_dump(exclude={"active_draft_id"}),
        active_draft_id=values.get("active_draft_id"),
        active_draft_version=values.get("active_draft_version"),
        active_task_context=public_task(values.get("active_task_context")),
        pending_approval=screen.approval,
        pending_interrupts=list(screen.interrupts.values()),
        pending_interrupt=next(iter(screen.interrupts.values()), None),
        canvases=[
            CanvasDetail.model_validate({"surfaceId": sid, **data})
            for sid, data in values.get("canvases", {}).items()
        ],
        timeline=page,
        has_more=more,
        next_before=page[0].cursor if more else None,
    )
