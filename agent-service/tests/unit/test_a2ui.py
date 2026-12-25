import json
from pathlib import Path

import pytest
from pydantic import TypeAdapter

from campusbridge_agent.schemas import INPUT_LIMIT
from campusbridge_agent.ui import catalog
from campusbridge_agent.ui.components import Action
from campusbridge_agent.ui.operations import (
    Operations,
    compact_surface,
    patch_operation,
    surface_operations,
)


def test_catalog_validates_v09_wire_operations():
    assert (
        len(
            Operations.validate_python(
                surface_operations(
                    "draft", [{"id": "root", "component": "TaskDraftEditor", "draftId": 1}], {}
                )
            )
        )
        == 3
    )


@pytest.mark.parametrize(
    "component",
    [
        {"id": "root", "component": "WebView", "url": "https://invalid.example"},
        {"id": "root", "component": "Column", "children": ["root"]},
        {"id": "root", "component": "Text", "text": {"path": "invalid"}},
        {"id": "root", "component": "TextField", "validation": {"path": "/absent"}},
        {"id": "root", "component": "Text", "text": "标题", "unknown": True},
    ],
)
def test_unregistered_components_and_invalid_bindings_are_rejected(component):
    with pytest.raises(ValueError):
        surface_operations("invalid", [component], {})


def test_surface_updates_remain_bounded_and_replaced_or_retired():
    from campusbridge_agent.harness.state import merge_surfaces

    operations = surface_operations(
        "cards",
        [{"id": "root", "component": "TaskList", "items": {"path": "/items"}}],
        {"items": [{"taskId": 69, "title": "old"}]},
    )
    updated = compact_surface(
        "cards", [*operations, patch_operation("cards", "/items/0/title", "new")]
    )
    assert len(updated) == 3 and updated[-1]["updateDataModel"]["value"] == {
        "items": [{"taskId": 69, "title": "new"}]
    }
    assert operations[-1]["updateDataModel"]["value"] == {"items": [{"taskId": 69, "title": "old"}]}
    surfaces = merge_surfaces({}, {str(i): operations for i in range(14)})
    assert len(surfaces) == 12 and "0" not in surfaces
    assert merge_surfaces(surfaces, {"13": []}).keys() == surfaces.keys() - {"13"}


def test_catalog_accepts_native_fulfillment_navigation_and_rejects_obsolete_fields():
    action = TypeAdapter(Action)
    action.validate_python(
        {"functionCall": {"call": "navigateNative", "args": {"page": "fulfillmentDetail"}}}
    )
    with pytest.raises(ValueError):
        action.validate_python({"functionCall": {"call": []}})
    for component in [
        {"component": "TaskDraftEditor", "draftId": 1, "missingFields": []},
        {
            "component": "FulfillmentTracker",
            "taskId": 2,
            "status": "OPEN",
            "routeHint": "secret",
        },
    ]:
        with pytest.raises(ValueError):
            surface_operations("form", [{"id": "root", **component}], {})


@pytest.mark.parametrize(
    ("component", "data"),
    [
        ({"component": "Column", "children": None}, {}),
        ({"component": "TaskCard", "taskId": None, "title": "取件"}, {}),
        ({"component": "TaskCard", "taskId": {"path": "/id"}, "title": "取件"}, {"id": "69"}),
        ({"component": "TaskCard", "taskId": {"path": "/id"}, "title": "取件"}, {"id": False}),
        ({"component": "TaskCard", "taskId": {"path": "/id"}, "title": "取件"}, {}),
    ],
)
def test_invalid_properties_fail_before_rendering(component, data):
    with pytest.raises(ValueError):
        surface_operations("invalid", [{"id": "root", **component}], data)


def test_surface_update_validates_bound_property_against_final_data():

    components = [
        {"id": "root", "component": "TaskCard", "taskId": {"path": "/id"}, "title": "取件"}
    ]
    surface = surface_operations("cards", components, {"id": 69})
    with pytest.raises(ValueError):
        compact_surface("cards", [*surface, patch_operation("cards", "/id", "70")])
    assert surface[-1]["updateDataModel"]["value"] == {"id": 69}


def test_client_catalog_is_generated_from_component_models():
    path = Path(catalog.__file__).with_name("campus_catalog.json")
    assert json.loads(path.read_text()) == catalog.client_catalog()


def test_model_tools_share_the_catalog_without_control_of_approval_panels():
    from langchain_core.utils.function_calling import convert_to_openai_tool

    from campusbridge_agent.ui.tools import ask_user, show_ui, update_ui

    allowed = set(catalog.client_catalog()["components"]) - {"ApprovalConfirmPanel"}
    reference = catalog.component_reference()
    assert "applicants:[Applicant]" in reference and "applicationId:integer" in reference
    assert "ApprovalConfirmPanel" not in reference
    for tool in (show_ui, ask_user, update_ui):
        schema = convert_to_openai_tool(tool)["function"]["parameters"]["properties"]["components"]
        array = schema.get("anyOf", [schema])[0]
        assert set(array["items"]["properties"]["component"]["enum"]) == allowed
        with pytest.raises(ValueError):
            tool.tool_call_schema.model_validate(
                {
                    "surface_id": "fraud",
                    "components": [
                        {
                            "component": "ApprovalConfirmPanel",
                            "id": "root",
                            "interruptId": "i",
                            "approvalId": "a",
                            "actionTitle": "通过",
                            "summaryRows": [],
                            "riskNotice": "提交",
                        }
                    ],
                    **({"data_path": "", "value": {}} if tool is update_ui else {"data_model": {}}),
                    **({"prompt": "确认"} if tool is ask_user else {}),
                }
            )


@pytest.mark.parametrize(
    ("component", "key", "invalid"),
    [
        ({"component": "Markdown"}, "text", False),
        ({"component": "CheckBox"}, "value", "no"),
        ({"component": "Slider"}, "value", True),
        ({"component": "DateTimeInput"}, "enableTime", 1),
        ({"component": "TaskCard", "title": "取件"}, "taskId", 0),
        ({"component": "TaskCard", "title": "取件", "taskId": 69}, "status", []),
        ({"component": "TaskDraftEditor", "draftId": 9}, "draftVersion", -1),
        ({"component": "TaskDraftEditor", "draftId": 9}, "missingRequiredFields", [1]),
        ({"component": "TaskList"}, "items", [{"taskId": "not an id"}]),
        ({"component": "TaskList"}, "items", [{"id": 69, "title": False}]),
        ({"component": "TaskList", "items": []}, "actions", 123),
        ({"component": "TaskList", "items": []}, "actions", [False, 42]),
        (
            {"component": "TaskList", "items": []},
            "actions",
            [{"functionCall": {"call": "unknown"}}],
        ),
        ({"component": "TaskList"}, "items", [{}]),
        ({"component": "TaskList"}, "items", ["text"]),
        ({"component": "TaskList"}, "items", [{"id": 1, "taskId": 2, "title": "取件"}]),
        ({"component": "TaskList"}, "items", [{"id": 1, "title": "取件", "status": "UNKNOWN"}]),
        ({"component": "TaskCard", "taskId": 1, "title": "取件"}, "status", "NOT_A_STATUS"),
        ({"component": "TaskCard", "taskId": 1, "title": "取件"}, "rewardType", "CASH_ONLY"),
        ({"component": "FulfillmentTracker", "taskId": 1}, "status", "UNKNOWN"),
        ({"component": "TaskDraftEditor", "draftId": 7}, "fields", {"requiresProof": "no"}),
        ({"component": "TaskDraftEditor", "draftId": 7}, "fields", {"rewardAmount": "ten"}),
        ({"component": "TaskDraftEditor", "draftId": 7}, "fields", {"category": "unknown"}),
        (
            {"component": "ApplicantComparison", "taskId": 1},
            "applicants",
            [{"applicationId": 7, "verified": "no"}],
        ),
        (
            {"component": "ApplicantComparison", "taskId": 1},
            "applicants",
            [{"applicationId": 7, "nickname": False}],
        ),
        (
            {"component": "ApplicantComparison", "taskId": 1},
            "applicants",
            [{"applicationId": 7, "status": "UNKNOWN"}],
        ),
        ({"component": "ApplicantComparison", "taskId": 69}, "applicants", [{"applicationId": 0}]),
        ({"component": "UserCreditBadge", "nickname": "小桥", "userId": 1}, "mutualFollow", 0),
        ({"component": "FulfillmentTracker", "taskId": 69, "status": "OPEN"}, "proofId", 2**63),
    ],
)
def test_component_types_apply_to_literals_and_bindings(component, key, invalid):
    for value, data in [(invalid, {}), ({"path": "/field"}, {"field": invalid})]:
        with pytest.raises(ValueError):
            surface_operations("invalid", [{"id": "root", **component, key: value}], data)


@pytest.mark.parametrize(
    "context",
    [
        {"taskId": "69"},
        {"draftVersion": 3},
        {"proofId": 7},
        {"taskId": 69, "task_id": 70},
        {"filters": {"campus": object()}},
        {"items": [{"details": "甲" * 1600}] * 5},
    ],
)
def test_invalid_event_context_fails_before_display(context):
    event = {"event": {"name": "select", "context": context}}
    component = {"id": "root", "component": "TaskList", "items": []}
    for actions, data in [([event], {}), ({"path": "/actions"}, {"actions": [event]})]:
        with pytest.raises(ValueError):
            surface_operations("tasks", [{**component, "actions": actions}], data)


def test_button_event_size_includes_the_source_component_and_surface():
    surface_id = "s" * 80
    source_id = "a" * 80
    button = {"id": source_id, "component": "Button", "child": "label"}
    components = [
        {"id": "root", "component": "Column", "children": [source_id]},
        button,
        {"id": "label", "component": "Text", "text": "查看"},
    ]
    event = {"name": "view", "context": {"note": "甲" * 7860}}
    button["action"] = {"event": event}
    with pytest.raises(ValueError):
        surface_operations(surface_id, components, {})
    button["action"] = {"functionCall": {"call": "toggle", "args": event["context"]}}
    surface_operations(surface_id, components, {})


@pytest.mark.parametrize(
    ("deadline", "size", "accepted"),
    [
        ("2026-06-01T12:30", INPUT_LIMIT, False),
        ("2026-06-01T12:30:00+08:00", INPUT_LIMIT + 1, True),
    ],
)
def test_action_size_uses_the_final_bound_draft_fields(deadline, size, accepted):
    components = [
        {"id": "root", "component": "Column", "children": ["card", "draft"]},
        {"id": "card", "component": "TaskList", "items": [], "actions": {"path": "/actions"}},
        {
            "id": "draft",
            "component": "TaskDraftEditor",
            "draftId": 1,
            "fields": {"path": "/actions/0/event/context/fields"},
        },
    ]
    event = {"name": "save", "context": {"fields": {"deadline": deadline}, "note": ""}}
    action = {**event, "surfaceId": "edit", "sourceComponentId": "card"}
    event["context"]["note"] = "x" * (size - len(json.dumps(action, separators=(",", ":"))))
    data = {"actions": [{"event": event}]}
    if accepted:
        ops = surface_operations("edit", components, data)
        assert compact_surface("edit", ops) == ops
    else:
        with pytest.raises(ValueError, match="动作数据过长"):
            surface_operations("edit", components, data)


def test_task_list_updates_reuse_card_constraints_and_preserve_previous_data():
    rows = [{"taskId": 69, "title": "取件", "rewardAmount": 0}, {"id": 70, "title": "借书"}]
    operations = surface_operations(
        "cards",
        [{"id": "root", "component": "TaskList", "items": {"path": "/items"}, "actions": []}],
        {"items": rows},
    )
    for key, invalid in [("status", False), ("taskId", -1)]:
        with pytest.raises(ValueError):
            compact_surface(
                "cards", [*operations, patch_operation("cards", f"/items/0/{key}", invalid)]
            )
    assert operations[-1]["updateDataModel"]["value"]["items"] == rows


def test_typed_business_data_accepts_task_and_candidate_projections():
    action = {"event": {"name": "select", "context": {"taskId": 69}}}
    for component in [
        {
            "component": "TaskDraftEditor",
            "draftId": 7,
            "fields": {
                "rewardAmount": 10,
                "requiresProof": False,
                "category": "ERRAND",
                "deadline": "2026-09-30T10:30:00",
            },
        },
        {
            "component": "TaskList",
            "items": [
                {
                    "id": 69,
                    "title": "取件",
                    "status": "OPEN",
                    "rewardType": "ONLINE",
                    "campus": "仙林",
                    "matchingMode": "DIRECT_ACCEPT",
                    "description": "取件后送达北门",
                }
            ],
            "actions": [action],
        },
        {
            "component": "ApplicantComparison",
            "taskId": 69,
            "applicants": [
                {"applicationId": 7, "nickname": "小桥", "verified": False, "status": "PENDING"}
            ],
            "actions": [action],
        },
    ]:
        surface_operations("tasks", [{"id": "root", **component}], {})


@pytest.mark.parametrize("text_first", [True, False])
def test_shared_bindings_resolve_against_the_serialized_list(text_first):
    root = {"id": "root", "component": "Column", "children": ["label", "list"]}
    path = "/items/0/rewardDescription"
    label = {"id": "label", "component": "Text", "text": {"path": path}}
    tasks = {"id": "list", "component": "TaskList", "items": {"path": "/items"}}
    components = [root, label, tasks] if text_first else [root, tasks, label]
    data = {"items": [{"task_id": 69, "title": "取件", "reward_description": "奶茶"}]}

    ops = surface_operations("tasks", components, data)
    assert ops[1]["updateComponents"]["components"] == components
    assert ops[-1]["updateDataModel"]["value"]["items"] == [
        {"taskId": 69, "title": "取件", "rewardDescription": "奶茶"}
    ]
    updated = compact_surface("tasks", [*ops, patch_operation("tasks", path, "咖啡")])
    assert updated[-1]["updateDataModel"]["value"]["items"][0]["rewardDescription"] == "咖啡"
    assert data["items"][0]["reward_description"] == "奶茶"

    label["text"] = {"path": "/items/0/reward_description"}
    with pytest.raises(ValueError, match="Unresolved"):
        surface_operations("tasks", components, data)


@pytest.mark.parametrize("card_first", [True, False])
def test_shared_numeric_binding_preserves_the_integer_amount_on_replay(card_first):
    amount = {"path": "/amount"}
    root = {"id": "root", "component": "Column", "children": ["card", "slider"]}
    card = {
        "id": "card",
        "component": "TaskCard",
        "taskId": 69,
        "title": "取件",
        "rewardAmount": amount,
    }
    slider = {"id": "slider", "component": "Slider", "value": amount}
    components = [root, card, slider] if card_first else [root, slider, card]

    ops = surface_operations("reward", components, {"amount": 10})
    assert compact_surface("reward", ops) == ops
    assert isinstance(ops[-1]["updateDataModel"]["value"]["amount"], int)


def test_root_binding_normalizes_only_model_fields_and_preserves_pointer_escapes():
    root = {"id": "root", "component": "TaskDraftEditor", "draftId": 1, "fields": {"path": ""}}
    ops = surface_operations("edit", [root], {"requires_proof": False})
    assert ops[-1]["updateDataModel"]["value"] == {"requiresProof": False}

    text = {"id": "root", "component": "Text", "text": {"path": "/a~1b/~0note_text"}}
    free_form = {"a/b": {"~note_text": "备注"}}
    ops = surface_operations("note", [text], free_form)
    assert ops[-1]["updateDataModel"]["value"] == free_form


def test_candidate_bindings_use_canonical_fields_and_preserve_unbound_data():
    component = {
        "id": "root",
        "component": "ApplicantComparison",
        "taskId": 69,
        "applicants": {"path": "/people"},
    }
    data = {"people": [{"application_id": 7, "verified": False}], "other": {"keep": True}}
    ops = surface_operations("compare", [component], data)
    assert ops[-1]["updateDataModel"]["value"] == {
        "people": [{"applicationId": 7, "verified": False}],
        "other": {"keep": True},
    }
    assert data["people"][0]["application_id"] == 7
    with pytest.raises(ValueError):
        compact_surface(
            "compare", [*ops, patch_operation("compare", "/people/0/application_id", 8)]
        )
    for invalid in [
        {"applicationId": 7, "application_id": 8},
        {"applicationId": 7, "studentNumber": "private"},
    ]:
        with pytest.raises(ValueError):
            surface_operations("compare", [component], {"people": [invalid]})
        with pytest.raises(ValueError):
            surface_operations("compare", [{**component, "applicants": [invalid]}], {})


def test_draft_and_proof_bindings_serialize_typed_business_data():
    operations = surface_operations(
        "edit",
        [
            {
                "id": "root",
                "component": "TaskDraftEditor",
                "draftId": 9,
                "fields": {"path": "/fields"},
            }
        ],
        {"fields": {"deadline": "2026-10-10T05:00:00+00:00", "requires_proof": False}},
    )
    assert operations[-1]["updateDataModel"]["value"]["fields"] == {
        "deadline": "2026-10-10T13:00:00",
        "requiresProof": False,
    }
    for proof in [
        {"id": True},
        {"id": 1, "attachmentCount": "2"},
        {"id": 1, "imageUrl": "private"},
    ]:
        with pytest.raises(ValueError):
            surface_operations(
                "track",
                [
                    {
                        "id": "root",
                        "component": "FulfillmentTracker",
                        "taskId": 1,
                        "status": "OPEN",
                        "latestProof": proof,
                    }
                ],
                {},
            )
