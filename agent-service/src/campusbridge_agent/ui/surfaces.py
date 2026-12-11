from typing import Any

from campusbridge_agent.auth.ephemeral import AuthorizedDeliveryHint
from campusbridge_agent.harness.state import PendingApproval
from campusbridge_agent.ui.catalog import patch_operation, surface_operations

DRAFT_SURFACE_ID = "active_draft"
DRAFT_COMPONENT = {
    "id": "root",
    "component": "TaskDraftEditor",
    "draftId": {"path": "/draft/draftId"},
    "persisted": {"path": "/draft/persisted"},
    "stateVersion": {"path": "/draft/stateVersion"},
    "fields": {"path": "/draft/fields"},
    "missingRequiredFields": {"path": "/draft/missingRequiredFields"},
}


def draft_operations(draft: dict, *, new: bool = False) -> list[dict]:
    if new:
        return surface_operations(DRAFT_SURFACE_ID, [DRAFT_COMPONENT], {"draft": draft})
    return [patch_operation(DRAFT_SURFACE_ID, "/draft", draft)]


def approval_operations(approval: PendingApproval, interrupt_id: str) -> tuple[str, list[dict]]:
    properties = {
        "interruptId": interrupt_id,
        "approvalId": approval["approval_id"],
        "stateVersion": approval["state_version"],
        "actionTitle": approval["action_title"],
        "summaryRows": [{"key": key, "value": value} for key, value in approval["summary"].items()],
        "riskNotice": approval["risk_summary"],
    }
    surface_id = f"panel_{approval['approval_id']}"
    root: dict[str, Any] = {"id": "root", "component": "ApprovalConfirmPanel"}
    root.update({key: {"path": f"/approval/{key}"} for key in properties})
    return surface_id, surface_operations(surface_id, [root], {"approval": properties})


def briefing_operations(briefing: dict) -> list[dict]:
    lines = []
    if briefing["unreadCount"]:
        lines.append(f"未读通知 {briefing['unreadCount']} 条")
    if briefing["pendingApplications"]:
        lines.append(f"待处理申请 {len(briefing['pendingApplications'])} 条")
    if briefing["pendingConfirmations"]:
        lines.append(f"待确认交付 {len(briefing['pendingConfirmations'])} 项")
    if not briefing["checkedInToday"]:
        lines.append("今日尚未签到")
    if briefing["expiringTasks"]:
        lines.append(f"即将截止的招募 {len(briefing['expiringTasks'])} 项")
    if not lines:
        return []
    children = ["summary", "review_button"]
    components = [
        {"id": "root", "component": "Card", "child": "body"},
        {"id": "body", "component": "Column", "children": children},
        {"id": "summary", "component": "Text", "text": {"path": "/summary"}},
        {
            "id": "review_button",
            "component": "Button",
            "child": "review_label",
            "action": {"event": {"name": "review_pending_briefing"}},
        },
        {"id": "review_label", "component": "Text", "text": "查看待办"},
    ]
    if not briefing["checkedInToday"]:
        children.append("check_in_button")
        components.extend(
            [
                {
                    "id": "check_in_button",
                    "component": "Button",
                    "child": "check_in_label",
                    "action": {"event": {"name": "daily_check_in"}},
                },
                {"id": "check_in_label", "component": "Text", "text": "签到"},
            ]
        )
    return surface_operations(
        "opening_briefing", components, {"summary": " · ".join(lines), "briefing": briefing}
    )


def delivery_operations(hint: AuthorizedDeliveryHint) -> tuple[str, list[dict]]:
    surface_id = f"delivery_{hint.fulfillment_id}"
    fields = {
        "taskId": hint.task_id,
        "fulfillmentId": hint.fulfillment_id,
        "status": hint.status,
        "routeHint": hint.route_hint,
    }
    root: dict[str, Any] = {"id": "root", "component": "FulfillmentTracker"}
    root.update({key: {"path": f"/fulfillment/{key}"} for key in fields})
    return surface_id, surface_operations(surface_id, [root], {"fulfillment": fields})
