from typing import Any

from langgraph.types import StateSnapshot

from campusbridge_agent.schemas import PendingApproval
from campusbridge_agent.ui.catalog import surface_operations


def approval_operations(approval: PendingApproval, interrupt_id: str) -> tuple[str, list[dict]]:
    properties = {
        "interruptId": interrupt_id,
        "approvalId": approval["approval_id"],
        "actionTitle": approval["action_title"],
        "summaryRows": [
            {"key": key, "value": value} for key, value in approval["locked_params"].items()
        ],
        "riskNotice": approval["risk_summary"],
    }
    surface_id = f"panel_{approval['approval_id']}"
    root: dict[str, Any] = {"id": "root", "component": "ApprovalConfirmPanel"}
    root.update({key: {"path": f"/approval/{key}"} for key in properties})
    return surface_id, surface_operations(surface_id, [root], {"approval": properties})


def interrupt_surfaces(snapshot: StateSnapshot) -> dict[str, list[dict]]:
    surfaces = {}
    for task in snapshot.tasks:
        for item in task.interrupts:
            pending = snapshot.values.get("pending_approval")
            if pending:
                key, operations = approval_operations(pending, item.id)
            elif item.value.get("type") == "ask_user":
                operations = item.value["operations"]
                key = operations[0]["createSurface"]["surfaceId"]
            else:
                continue
            surfaces[key] = operations
    return surfaces


def pending_interrupt(snapshot: StateSnapshot) -> dict[str, Any] | None:
    pending: PendingApproval | None = snapshot.values.get("pending_approval")
    for task in snapshot.tasks:
        for item in task.interrupts:
            if pending:
                raw_type = item.value.get("type")
                if raw_type in {"authentication_required", "connection_retry"}:
                    reason = raw_type.upper()
                    message = item.value["message"]
                else:
                    reason = "tool_approval"
                    message = pending["action_title"]
                return {
                    "interruptId": item.id,
                    "reason": reason,
                    "message": message,
                    "surfaceId": f"panel_{pending['approval_id']}",
                    "approvalId": pending["approval_id"],
                }
            if item.value.get("type") == "ask_user":
                operations = item.value["operations"]
                return {
                    "interruptId": item.id,
                    "reason": "ask_user",
                    "message": item.value["message"],
                    "surfaceId": operations[0]["createSurface"]["surfaceId"],
                }
    return None
