import json
from datetime import datetime, timedelta

from langchain_core.messages import AIMessage, HumanMessage, ToolMessage
from langgraph.types import StateSnapshot

from campusbridge_agent.harness.state import ApprovalDetail, TaskContextView
from campusbridge_agent.ui.catalog import compact_surface
from campusbridge_agent.ui.surfaces import interrupt_surfaces, pending_interrupt


def _message_text(content: object) -> str:
    if isinstance(content, str):
        return content
    if isinstance(content, list):
        parts = [item.get("text", "") if isinstance(item, dict) else str(item) for item in content]
        return "".join(part for part in parts if isinstance(part, str))
    return str(content)


def thread_timeline(
    snapshot: StateSnapshot, thread_created_at: datetime, before: str | None, limit: int
) -> dict:
    values = snapshot.values
    items = []
    surface_times = {}
    for index, message in enumerate(values.get("messages", [])):
        created_at = message.response_metadata.get("createdAt")
        if created_at is None:
            created_at = (thread_created_at + timedelta(microseconds=index)).isoformat()
        if isinstance(message, AIMessage):
            for call in message.tool_calls:
                if call["name"] == "show_ui" and (key := call["args"].get("surface_id")):
                    surface_times.setdefault(key, created_at)
        if isinstance(message, ToolMessage) and (key := message.response_metadata.get("surfaceId")):
            surface_times[key] = created_at
        user_reply = isinstance(message, ToolMessage) and message.response_metadata.get("userReply")
        if isinstance(message, HumanMessage) and message.response_metadata.get(
            "internalUserAction"
        ):
            continue
        if not (user_reply or isinstance(message, (HumanMessage, AIMessage))):
            continue
        if user_reply and isinstance(message.content, str):
            payload = json.loads(message.content)
            if isinstance(payload, str):
                if payload:
                    items.append(
                        {
                            "itemId": f"message:{message.id}",
                            "kind": "message",
                            "createdAt": created_at,
                            "role": "user",
                            "content": payload,
                        }
                    )
            else:
                items.append(
                    {
                        "itemId": f"form_reply:{message.id}",
                        "kind": "form_reply",
                        "createdAt": created_at,
                        "role": "user",
                        "payload": payload,
                    }
                )
            continue
        text = _message_text(message.content)
        if not text:
            continue
        items.append(
            {
                "itemId": f"message:{message.id}",
                "kind": "message",
                "createdAt": created_at,
                "role": "user" if isinstance(message, HumanMessage) else "assistant",
                "content": text,
            }
        )
    surfaces = values.get("ui_surfaces", {})
    pending = values.get("pending_approval") if snapshot.interrupts else None
    interrupted = interrupt_surfaces(snapshot)
    for key in interrupted:
        surface_times[key] = pending["created_at"] if pending else snapshot.created_at
    for key, operations in (surfaces | interrupted).items():
        if key in surface_times:
            items.append(
                {
                    "itemId": f"surface:{key}",
                    "kind": "surface",
                    "createdAt": surface_times[key],
                    "surfaceId": key,
                    "operations": compact_surface(key, operations)
                    if len(operations) > 3
                    else operations,
                }
            )

    def cursor(item):
        return item["createdAt"] + "|" + item["itemId"]

    items.sort(key=cursor)
    if before:
        items = [item for item in items if cursor(item) < before]
    page = items[-limit:]
    more = len(items) > limit
    return {
        "timeline": page,
        "hasMore": more,
        "nextBefore": cursor(page[0]) if more else None,
        "activeDraftId": values.get("active_draft_id"),
        "activeDraftVersion": values.get("active_draft_version"),
        "activeTaskContext": TaskContextView.model_validate(active).model_dump(
            by_alias=True, exclude_unset=True
        )
        if (active := values.get("active_task_context"))
        else None,
        "pendingApproval": ApprovalDetail.model_validate(pending) if pending else None,
        "pendingInterrupt": pending_interrupt(snapshot),
    }
