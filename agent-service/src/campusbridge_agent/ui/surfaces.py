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


def approval_operations(approval: dict, interrupt_id: str) -> tuple[str, list[dict]]:
    properties = {
        "interruptId": interrupt_id,
        "approvalId": approval["approval_id"],
        "stateVersion": approval["state_version"],
        "actionTitle": approval["action_title"],
        "summaryRows": [{"key": key, "value": value} for key, value in approval["summary"].items()],
        "riskNotice": approval["risk_summary"],
    }
    surface_id = f"panel_{approval['approval_id']}"
    root = {"id": "root", "component": "ApprovalConfirmPanel"}
    root.update({key: {"path": f"/approval/{key}"} for key in properties})
    return surface_id, surface_operations(surface_id, [root], {"approval": properties})
