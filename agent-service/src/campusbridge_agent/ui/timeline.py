import json
from datetime import timedelta
from typing import Annotated, Literal

from langchain_core.messages import AIMessage, BaseMessage, HumanMessage, ToolMessage
from langgraph.types import StateSnapshot
from pydantic import Field, JsonValue

from campusbridge_agent.harness.state import ApprovalDetail, TaskContextView, public_task
from campusbridge_agent.memory.threads import ThreadView
from campusbridge_agent.schemas import ApiModel
from campusbridge_agent.ui.catalog import Operation, Operations
from campusbridge_agent.ui.surfaces import PendingInterrupt, interrupt_surfaces, pending_interrupt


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


class ThreadDetail(ThreadView):
    timeline: list[Annotated[MessageItem | FormReply | SurfaceItem, Field(discriminator="kind")]]
    has_more: bool
    next_before: str | None
    active_draft_version: int | None
    active_task_context: TaskContextView | None
    pending_approval: ApprovalDetail | None
    pending_interrupt: PendingInterrupt | None


def conversation_item(message: BaseMessage, created_at: str) -> MessageItem | FormReply | None:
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
    items: list[MessageItem | FormReply | SurfaceItem] = []
    surface_times: dict[str, str] = {}
    for index, message in enumerate(values.get("messages", [])):
        created_at = message.response_metadata.get("createdAt")
        if created_at is None:
            created_at = (thread.created_at + timedelta(microseconds=index)).isoformat()
        if isinstance(message, AIMessage):
            for call in message.tool_calls:
                if call["name"] == "show_ui" and (key := call["args"].get("surface_id")):
                    surface_times.setdefault(key, created_at)
        if isinstance(message, ToolMessage) and (key := message.response_metadata.get("surfaceId")):
            surface_times[key] = created_at
        if item := conversation_item(message, created_at):
            items.append(item)

    pending = values.get("pending_approval") if snapshot.interrupts else None
    interrupted = interrupt_surfaces(snapshot)
    for key in interrupted:
        surface_times[key] = (
            pending["created_at"]
            if pending
            else snapshot.created_at or thread.created_at.isoformat()
        )
    surfaces = values.get("ui_surfaces", {}) | interrupted
    for key, operations in surfaces.items():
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
        pending_approval=ApprovalDetail.model_validate(pending) if pending else None,
        pending_interrupt=pending_interrupt(snapshot),
        timeline=page,
        has_more=more,
        next_before=page[0].cursor if more else None,
    )
