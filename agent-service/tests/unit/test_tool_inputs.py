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
        ("edit_task", {"task_id": 69, "fields": {"deliveryDeadline": "1780000000"}}),
        ("extend_task_deadline", {"task_id": 69, "delivery_deadline": 1780000000}),
        ("cancel_task", {"task_id": 69, "prefill_new_draft": "false"}),
        ("search_open_tasks", {"page": True}),
        ("list_pending_tasks", {"count_only": 1}),
    ],
)
async def test_tool_arguments_reject_coercion(schemas, name, arguments):
    with pytest.raises(ValidationError):
        schemas[name].model_validate(arguments)


def test_draft_patch_preserves_explicit_null_false_and_business_time():
    fields = DraftFields.model_validate(
        {"rewardAmount": None, "requiresProof": False, "deadline": "2030-04-12T02:30:00Z"}
    )
    assert fields.patch() == {
        "rewardAmount": None,
        "requiresProof": False,
        "deadline": "2030-04-12T10:30:00",
    }


async def test_all_tool_schemas_reject_unknown_arguments(schemas):
    for schema in schemas.values():
        assert schema.model_json_schema()["additionalProperties"] is False
    with pytest.raises(ValidationError, match="extra_forbidden"):
        schemas["publish_task"].model_validate({"draftId": 101})


def test_approval_reference_survives_checkpoint_and_remains_immutable():
    from campusbridge_agent.tools.common import PreparedWrite
    from campusbridge_agent.tools.tasks import TaskTerms

    terms = TaskTerms(task_id=69, terms_version=3)
    pending = PreparedWrite("接单", {"title": "取件"}, "确认接单", terms)
    saved = pending.locked_params()
    assert saved == {"taskId": 69, "termsVersion": 3, "title": "取件"}
    assert TaskTerms.model_validate(saved) == terms
    with pytest.raises(ValidationError, match="frozen_instance"):
        terms.terms_version = 4
    with pytest.raises(ValidationError):
        TaskTerms.model_validate({**saved, "termsVersion": "3"})
