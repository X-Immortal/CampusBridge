from unittest.mock import Mock

from jsonschema import Draft202012Validator

from campusbridge_agent.clients.business_api import BusinessApi
from campusbridge_agent.clients.generated.operations import OPERATIONS
from campusbridge_agent.harness.approval import BusinessTools
from campusbridge_agent.memory.settings import AccountSettings
from campusbridge_agent.tools.catalog import EXPOSED_OPERATIONS
from campusbridge_agent.tools.registry import WRITE_TOOLS, ToolRegistry
from campusbridge_agent.ui.catalog import client_catalog

LOW_RISK_TOOLS = {"create_task_draft", "update_task_draft"}
HIGH_IMPACT_TOOLS = {
    "delete_task_draft",
    "publish_task",
    "publish_task_draft",
    "cancel_task",
    "edit_task",
    "accept_task_directly",
    "submit_task_application",
    "withdraw_task_application",
    "select_task_applicant",
    "submit_completion_proof",
    "confirm_completion",
    "reject_completion",
    "extend_task_deadline",
    "handle_task_release",
    "request_task_release",
    "open_task_dispute",
    "add_dispute_evidence",
    "submit_fulfillment_review",
    "publish_community_post",
    "reply_to_post",
}


async def test_all_business_tools_and_approve_or_reject_registry():
    business = BusinessApi("http://business")
    try:
        registry = ToolRegistry.build(business)
        assert set(registry.tools) == set(EXPOSED_OPERATIONS.values())
        assert len(registry.tools) == len(EXPOSED_OPERATIONS)
        assert registry.verified_only <= registry.tools.keys()
        for name, tool in registry.tools.items():
            schema = OPERATIONS[name].schema
            Draft202012Validator.check_schema(schema)
            assert tool.args == schema["properties"]
            assert not {"client", "runtime", "bearer_token"} & tool.args.keys()
            assert schema["additionalProperties"] is False
        middleware = BusinessTools(registry, Mock(spec=AccountSettings))
        assert WRITE_TOOLS == LOW_RISK_TOOLS | HIGH_IMPACT_TOOLS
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
