import pytest
import pytest_asyncio
from langchain_core.utils.function_calling import convert_to_openai_tool
from support import business_id

from campusbridge_agent.clients.business_api import BusinessApi
from campusbridge_agent.tools.registry import ToolRegistry


@pytest_asyncio.fixture(scope="module", loop_scope="module")
async def registry():
    business = BusinessApi("http://business")
    try:
        yield ToolRegistry.build(business)
    finally:
        await business.close()


@pytest.mark.parametrize(
    ("name", "arguments"),
    [
        ("create_task_draft", {"campus": "不存在的校区"}),
        ("create_task_draft", {"category": "UNKNOWN"}),
        ("create_task_draft", {"rewardAmount": True}),
        ("create_task_draft", {"rewardAmount": "20"}),
        ("create_task_draft", {"requiresProof": "yes"}),
        ("create_task_draft", {"deadline": 3}),
        ("create_task_draft", {"deliveryDeadline": "1780000000"}),
        (
            "extend_task_deadline",
            {"taskId": business_id(69), "deliveryDeadline": "2026-12-12T11:00:00"},
        ),
        ("accept_task_directly", {"taskId": business_id(69), "termsVersion": "3"}),
        ("search_open_tasks", {"page": True}),
        ("list_notifications", {"size": 101}),
        ("list_notifications", {"types": ["unknown"]}),
        ("create_task_draft", {"draftId": business_id(1)}),
        ("get_my_points", {"userId": business_id(1)}),
        ("get_my_profile", {"userId": business_id(1)}),
        ("get_task_draft", {"draftId": 7.5}),
        ("get_task_draft", {"draftId": 7}),
        ("get_task_draft", {"draftId": "7"}),
    ],
)
async def test_openapi_input_rejects_invalid_arguments(registry, name, arguments):
    assert not registry.validators[name].is_valid(arguments)


@pytest.mark.parametrize(
    ("name", "required"),
    [
        ("select_task_applicant", {"taskId", "applicationId", "termsVersion"}),
        ("confirm_completion", {"taskId", "proofId"}),
        ("reject_completion", {"taskId", "proofId", "reason"}),
        ("update_task_draft", {"draftId", "draftVersion"}),
        ("create_task_draft", set()),
        ("delete_task_draft", {"draftId", "draftVersion"}),
        ("submit_task_application", {"taskId", "message", "termsVersion"}),
        ("add_dispute_evidence", {"id", "note"}),
        ("reply_to_post", {"postId", "content"}),
    ],
)
async def test_model_sees_the_same_required_parameters_as_the_validator(registry, name, required):
    tool = convert_to_openai_tool(registry.tools[name])["function"]
    assert tool["parameters"] == registry.validators[name].schema
    assert set(tool["parameters"]["required"]) == required


async def test_tool_descriptions_explain_eligibility_and_full_updates(registry):
    draft = convert_to_openai_tool(registry.tools["update_task_draft"])["function"]
    assert "校园实名认证" in draft["description"]
    assert "全量替换" in draft["description"]
    assert "校园实名认证" in registry.tools["accept_task_directly"].description


async def test_direct_and_draft_publication_share_only_the_task_fields(registry):
    direct = registry.validators["publish_task"].schema
    draft = registry.validators["publish_task_draft"].schema
    keys = {"draftId", "draftVersion"}
    assert keys.isdisjoint(direct["properties"])
    assert draft["properties"].keys() == direct["properties"].keys() | keys
    assert set(draft["required"]) == set(direct["required"]) | keys
    assert direct["properties"]["title"]["maxLength"] == 100


async def test_nullable_body_fields_and_referenced_enums_are_self_contained(registry):
    fields = {
        "campus": "鼓楼",
        "category": "ERRAND",
        "matchingMode": None,
        "rewardType": None,
        "deadline": None,
    }
    registry.validate("create_task_draft", fields)
    tool = convert_to_openai_tool(registry.tools["create_task_draft"])["function"]
    assert "鼓楼" in tool["parameters"]["properties"]["campus"]["oneOf"][0]["enum"]
