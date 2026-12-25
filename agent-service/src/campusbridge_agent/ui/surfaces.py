from ag_ui.core import Interrupt as UiInterrupt
from langgraph.types import Interrupt, StateSnapshot
from pydantic import Field

from campusbridge_agent.harness.state import (
    ApprovalDecision,
    ApprovalReply,
    InterruptReason,
    SurfaceMap,
)
from campusbridge_agent.schemas import ApiModel, JsonObject, PendingApproval
from campusbridge_agent.ui.operations import surface_operations


class PendingInterrupt(ApiModel):
    interrupt_id: str
    reason: InterruptReason
    message: str
    surface_id: str
    approval_id: str | None = Field(default=None, exclude_if=lambda value: value is None)


def describe_interrupt(raw: Interrupt, pending: PendingApproval | None) -> PendingInterrupt:
    value = raw.value
    if not pending:
        return PendingInterrupt(
            interrupt_id=raw.id,
            reason=InterruptReason.ASK_USER,
            message=value["message"],
            surface_id=value["operations"][0]["createSurface"]["surfaceId"],
        )
    reason = InterruptReason.TOOL_APPROVAL
    message = pending["action_title"]
    if value.get("type") in (
        InterruptReason.AUTHENTICATION_REQUIRED.lower(),
        InterruptReason.CONNECTION_RETRY.lower(),
    ):
        reason = InterruptReason(value["type"].upper())
        message = value["message"]
    return PendingInterrupt(
        interrupt_id=raw.id,
        reason=reason,
        message=message,
        surface_id=f"panel_{pending['approval_id']}",
        approval_id=pending["approval_id"],
    )


def approval_operations(approval: PendingApproval, info: PendingInterrupt) -> list[JsonObject]:
    properties: JsonObject = {
        "interruptId": info.interrupt_id,
        "approvalId": approval["approval_id"],
        "actionTitle": approval["action_title"],
        "summaryRows": [
            {"key": key, "value": value} for key, value in approval["locked_params"].items()
        ],
        "riskNotice": approval["risk_summary"],
    }
    root: JsonObject = {"id": "root", "component": "ApprovalConfirmPanel"}
    for key in properties:
        root[key] = {"path": f"/approval/{key}"}
    return surface_operations(info.surface_id, [root], {"approval": properties})


def interrupt_surfaces(snapshot: StateSnapshot) -> SurfaceMap:
    pending: PendingApproval | None = snapshot.values.get("pending_approval")
    surfaces = {}
    for raw in snapshot.interrupts:
        info = describe_interrupt(raw, pending)
        surfaces[info.surface_id] = (
            approval_operations(pending, info) if pending else raw.value["operations"]
        )
    return surfaces


def pending_interrupt(snapshot: StateSnapshot) -> PendingInterrupt | None:
    if not snapshot.interrupts:
        return None
    return describe_interrupt(snapshot.interrupts[0], snapshot.values.get("pending_approval"))


def describe_outcome(items: list[UiInterrupt], snapshot: StateSnapshot) -> None:
    pending: PendingApproval | None = snapshot.values.get("pending_approval")
    by_id = {raw.id: raw for raw in snapshot.interrupts}
    for item in items:
        info = describe_interrupt(by_id[item.id], pending)
        item.reason = info.reason
        item.message = info.message
        if not pending:
            item.metadata = {"surfaceId": info.surface_id}
            item.response_schema = None
            continue
        item.tool_call_id = pending["tool_call_id"]
        item.metadata = {
            "approvalId": pending["approval_id"],
            "allowedDecisions": list(ApprovalDecision),
        }
        schema = ApprovalReply.model_json_schema()
        schema["properties"]["approvalId"]["const"] = pending["approval_id"]
        item.response_schema = schema
