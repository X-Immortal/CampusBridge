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
from campusbridge_agent.ui.operations import Operation, Operations
from campusbridge_agent.ui.surfaces import PendingInterrupt, SurfaceState


class TimelineItem(ApiModel):
    item_id: str
    created_at: str

    @property
    def cursor(self) -> str:
        return f"{self.created_at}|{self.item_id}"


class MessageItem(TimelineItem):
    kind: Literal["message"]
    role: Literal["user", "assistant"]
    content: str


class FormReply(TimelineItem):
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
        Annotated[MessageItem | FormReply | DecisionItem | SurfaceItem, Field(discriminator="kind")]
    ]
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
    if isinstance(message, ToolMessage) and message.response_metadata.get("userReply"):
        reply = json.loads(message.text)
        if not isinstance(reply, str):
            return FormReply(
                item_id=f"form_reply:{message.id}",
                kind="form_reply",
                created_at=created_at,
                role="user",
                payload=reply,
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
    )


def thread_detail(
    snapshot: StateSnapshot, thread: ThreadView, before: str | None, limit: int
) -> ThreadDetail:
    values = snapshot.values
    items: list[MessageItem | FormReply | DecisionItem | SurfaceItem] = []
    surface_times: dict[str, str] = {}
    for index, message in enumerate(values.get("messages", [])):
        created_at = message.response_metadata.get("createdAt")
        if created_at is None:
            created_at = (thread.created_at + timedelta(microseconds=index)).isoformat()
        if isinstance(message, ToolMessage) and (key := message.response_metadata.get("surfaceId")):
            surface_times[key] = created_at
        if item := conversation_item(message, created_at):
            items.append(item)

    screen = SurfaceState.from_checkpoint(snapshot)
    for info in screen.interrupts.values():
        if info.surface_id:
            surface_times[info.surface_id] = snapshot.created_at or thread.created_at.isoformat()
    for key, operations in screen.operations.items():
        if key in surface_times:
            items.append(
                SurfaceItem(
                    item_id=f"surface:{key}",
                    kind="surface",
                    created_at=surface_times[key],
                    surface_id=key,
                    operations=Operations.validate_python(operations),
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
        timeline=page,
        has_more=more,
        next_before=page[0].cursor if more else None,
    )
