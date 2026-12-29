import pytest
import pytest_asyncio
from pydantic import ValidationError

from campusbridge_agent.clients.business_api import BusinessApi
from campusbridge_agent.clients.drafts import DraftFields
from campusbridge_agent.tools.registry import ToolRegistry


@pytest_asyncio.fixture(scope="module", loop_scope="module")
async def schemas():
    business = BusinessApi("http://business")
    try:
        yield {
            tool.name: tool.tool_call_schema for tool in ToolRegistry.build(business).tools.values()
        }
    finally:
        await business.close()


@pytest.mark.parametrize(
    ("name", "arguments"),
    [
        ("save_task_draft", {"fields": {"rewardAmount": True}}),
        ("save_task_draft", {"fields": {"rewardAmount": "20"}}),
        ("save_task_draft", {"fields": {"requiresProof": "yes"}}),
        ("save_task_draft", {"fields": {"deadline": 3}}),
        ("save_task_draft", {"fields": {"deliveryDeadline": "1780000000"}}),
        ("extend_task_deadline", {"task_id": 69, "delivery_deadline": 1780000000}),
        ("accept_task_directly", {"task_id": 69, "terms_version": "3"}),
        ("search_open_tasks", {"page": True}),
        ("list_pending_tasks", {"count_only": 1}),
    ],
)
async def test_tool_arguments_reject_coercion(schemas, name, arguments):
    with pytest.raises(ValidationError):
        schemas[name].model_validate(arguments)


def test_draft_request_preserves_false_and_business_time():
    fields = DraftFields.model_validate(
        {"rewardAmount": None, "requiresProof": False, "deadline": "2030-04-12T02:30:00Z"}
    )
    assert fields.request_fields() == {
        "requiresProof": False,
        "deadline": "2030-04-12T10:30:00",
    }


async def test_all_tool_schemas_reject_unknown_arguments(schemas):
    for schema in schemas.values():
        assert schema.model_json_schema()["additionalProperties"] is False
    with pytest.raises(ValidationError, match="extra_forbidden"):
        schemas["publish_task"].model_validate({"draftId": 101})


@pytest.mark.parametrize(
    ("tool", "args", "missing"),
    [
        ("publish_task", {}, "fields"),
        (
            "edit_task",
            {"task_id": 69, "terms_version": 3, "fields": {"title": "新标题"}},
            "description",
        ),
        ("delete_task_draft", {"draft_id": 9}, "draft_version"),
        ("accept_task_directly", {"task_id": 69}, "terms_version"),
        ("submit_task_application", {"task_id": 69, "message": "今晚能送到"}, "terms_version"),
        ("select_task_applicant", {"task_id": 69, "application_id": 7}, "terms_version"),
        ("handle_completion_proof", {"task_id": 69, "action": "confirm"}, "proof_id"),
        ("handle_task_release", {"task_id": 69, "action": "ACCEPT"}, "negotiation_id"),
    ],
)
async def test_required_business_arguments(schemas, tool, args, missing):
    with pytest.raises(ValidationError) as error:
        schemas[tool].model_validate(args)
    assert any(issue["loc"][-1] == missing for issue in error.value.errors())
