from inspect import signature
from unittest.mock import Mock

from campusbridge_agent.clients.business_api import BusinessApi
from campusbridge_agent.harness.approval import ApproveOrReject
from campusbridge_agent.memory.executions import Executions
from campusbridge_agent.tools.registry import ToolRegistry
from campusbridge_agent.ui.catalog import client_catalog

READ_TOOLS = {
    "list_pending_tasks",
    "list_my_applications",
    "get_task_reviews",
    "list_task_deadline_changes",
    "search_users_by_nickname",
    "get_my_account_overview",
    "get_user_public_profile",
    "list_unread_notifications",
    "search_open_tasks",
    "get_task_detail",
    "list_my_tasks",
    "list_my_task_drafts",
    "get_task_draft",
    "list_task_applications",
    "list_my_fulfillments",
    "get_fulfillment_detail",
    "search_community_posts",
}
LOW_RISK_TOOLS = {"save_task_draft", "copy_task_to_draft"}
HIGH_IMPACT_TOOLS = {
    "delete_task_draft",
    "publish_task",
    "cancel_task",
    "edit_task",
    "accept_task_directly",
    "submit_task_application",
    "withdraw_task_application",
    "select_task_applicant",
    "submit_completion_proof",
    "handle_completion_proof",
    "extend_task_deadline",
    "handle_task_release",
    "request_task_release",
    "manage_task_dispute",
    "submit_fulfillment_review",
    "publish_community_post",
}


async def test_all_business_tools_and_approve_or_reject_registry():
    business = BusinessApi("http://business")
    try:
        registry = ToolRegistry.build(business)
        assert registry.direct_writes.keys() == LOW_RISK_TOOLS
        assert registry.tools.keys() == READ_TOOLS | LOW_RISK_TOOLS | HIGH_IMPACT_TOOLS
        for tool in registry.tools.values():
            assert "runtime" not in tool.tool_call_schema.model_fields
            assert "bearer_token" not in tool.tool_call_schema.model_fields
        for name, prepare in registry.preflight.items():
            fields = registry.tools[name].tool_call_schema.model_fields
            signature(prepare).bind(None, None, **dict.fromkeys(fields))
        middleware = ApproveOrReject(registry.preflight, Mock(spec=Executions))
        assert middleware.interrupt_mode == "per_call"
        assert middleware.interrupt_on.keys() == HIGH_IMPACT_TOOLS
        assert all(
            config["allowed_decisions"] == ["approve", "reject"]
            for config in middleware.interrupt_on.values()
        )
    finally:
        await business.close()


def test_all_business_components_are_catalogued():
    assert {
        "TaskCard",
        "TaskList",
        "TaskDraftEditor",
        "ApplicantComparison",
        "UserCreditBadge",
        "FulfillmentTracker",
    } <= client_catalog()["components"].keys()
