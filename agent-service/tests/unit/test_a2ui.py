import json
from pathlib import Path

import pytest
from a2ui.core.resolution.data_context import DataContext
from a2ui.utils.renderer_state import RendererState
from langchain_core.utils.function_calling import convert_to_openai_tool

from campusbridge_agent.ui import catalog
from campusbridge_agent.ui.components import UserAction
from campusbridge_agent.ui.operations import (
    Operations,
    commit_surface,
    component_update,
    patch_operation,
    surface_operations,
)
from campusbridge_agent.ui.tools import open_canvas, show_ui, update_canvas


def render(components, data=None):
    return commit_surface("demo", surface_operations("demo", components, data or {}))


def test_client_and_model_tools_share_the_sdk_catalog():
    path = Path(catalog.__file__).with_name("campus_catalog.json")
    exported = json.loads(path.read_text())
    assert exported == catalog.CAMPUS.to_json()
    allowed = set(exported["components"])
    assert {"Column", "TextField", "TaskCard", "TaskDraftEditor", "ApplicantComparison"} <= allowed
    assert "ApprovalConfirmPanel" not in allowed
    for tool in (show_ui, open_canvas, update_canvas):
        schema = convert_to_openai_tool(tool)["function"]["parameters"]["properties"]["components"]
        array = schema.get("anyOf", [schema])[0]
        assert set(array["items"]["properties"]["component"]["enum"]) == allowed


def test_skill_example_accepts_an_empty_field_and_submits_the_actual_value():
    skill = Path(__file__).resolve().parents[2] / "skills/a2ui/SKILL.md"
    text = skill.read_text()
    args = json.loads(text.split("```json")[1].split("```")[0])
    state = RendererState([catalog.CAMPUS])
    operations = surface_operations(**args)
    state.commit(Operations.validate_python(operations))
    surface = state.get_surface(args["surface_id"])
    assert not surface.send_data_model
    surface.data_model.set("/location", "东门")
    send = next(c for c in surface.components_model.values if c.type == "Button")
    resolved = DataContext(surface).resolve_action(send.properties["action"])
    action = UserAction(
        surface_id=args["surface_id"], source_component_id=send.id, **resolved["event"]
    )
    assert json.loads(action.content)["context"] == {"location": "东门"}


@pytest.mark.parametrize(
    "components",
    [
        [{"id": "root", "component": "ApprovalConfirmPanel"}],
        [{"id": "root", "component": "Column", "children": ["missing"]}],
        [{"id": "root", "component": "Column", "children": ["root"]}],
        [{"id": "root", "component": "Text", "text": "标题", "unknown": True}],
        [{"id": "root", "component": "TaskDraftEditor", "missingFields": []}],
        [{"id": "root", "component": "Text", "text": "重复"}] * 2,
        [
            {"id": "root", "component": "Text", "text": "主标题"},
            {"id": "unused", "component": "Text", "text": "游离内容"},
        ],
    ],
)
def test_renderer_rejects_invalid_catalog_entries_and_topology(components):
    with pytest.raises(ValueError):
        render(components)


@pytest.mark.parametrize(
    ("component", "field", "invalid"),
    [
        ({"component": "TaskCard", "title": "取件"}, "taskId", False),
        ({"component": "TaskCard", "title": "取件", "taskId": 69}, "status", "UNKNOWN"),
        ({"component": "TaskList"}, "items", [{"id": 1, "taskId": 2, "title": "取件"}]),
        (
            {"component": "TaskList", "items": []},
            "actions",
            [{"functionCall": {"call": "unknown", "args": {}}}],
        ),
        ({"component": "TaskDraftEditor"}, "fields", {"rewardAmount": "ten"}),
        ({"component": "ApplicantComparison", "taskId": 69}, "applicants", [{"applicationId": 0}]),
        ({"component": "UserCreditBadge", "nickname": "小桥", "userId": 1}, "mutualFollow", 0),
        (
            {"component": "FulfillmentTracker", "taskId": 69, "status": "OPEN"},
            "latestProof",
            {"id": True},
        ),
    ],
)
def test_campus_component_values_are_checked_when_present(component, field, invalid):
    for value, data in [(invalid, {}), ({"path": "/field"}, {"field": invalid})]:
        with pytest.raises(ValueError):
            render([{"id": "root", **component, field: value}], data)


def test_catalog_checks_local_functions_and_accepts_dynamic_event_context():
    def button(action):
        return [
            {"id": "root", "component": "Button", "action": action, "child": "caption"},
            {"id": "caption", "component": "Text", "text": "查看凭证"},
        ]

    render(
        button({"functionCall": {"call": "navigateNative", "args": {"page": "fulfillmentDetail"}}})
    )
    with pytest.raises(ValueError):
        render(button({"functionCall": {"call": "navigateNative", "args": {"page": "unknown"}}}))
    event = {"name": "choose", "context": {"proofId": {"path": "/selected"}}}
    ops = render(button({"event": event}), {"selected": 7})
    assert ops[1]["updateComponents"]["components"][0]["action"] == {"event": event}
    submitted = UserAction(
        name="choose",
        surface_id="demo",
        source_component_id="root",
        context={"proofId": 7, "extra": {"ids": [8, 9]}},
    )
    assert json.loads(submitted.content)["context"] == submitted.context


def test_canvas_patch_is_replayable_and_preserves_the_previous_snapshot():
    components = [
        {"id": "root", "component": "Column", "children": ["editor", "text"]},
        {"id": "editor", "component": "TaskDraftEditor", "fields": {"path": "/fields"}},
        {"id": "text", "component": "Text", "text": {"path": "/a~1b/~0note_text"}},
    ]
    fields = {"rewardAmount": 10, "deadline": "2027-01-01T05:00:00Z", "requiresProof": False}
    data = {"fields": fields, "a/b": {"~note_text": "备注"}}
    original = surface_operations("demo", components, data, presentation="canvas")
    changes = [
        patch_operation("demo", "/fields/rewardAmount", 15),
        patch_operation("demo", "/a~1b/~0note_text", "补充信息"),
        component_update("demo", [{"id": "text", "component": "Text", "text": "更新"}]),
    ]
    updated = commit_surface("demo", changes, previous=original)
    assert len(updated) == 3 and commit_surface("demo", updated) == updated
    assert updated[0]["createSurface"]["sendDataModel"] is True
    assert updated[-1]["updateDataModel"]["value"] == {
        "fields": {**fields, "rewardAmount": 15},
        "a/b": {"~note_text": "补充信息"},
    }
    assert original[-1]["updateDataModel"]["value"]["fields"]["rewardAmount"] == 10
    assert original[1]["updateComponents"]["components"][2]["text"] == {"path": "/a~1b/~0note_text"}
    with pytest.raises(ValueError):
        commit_surface(
            "demo", [patch_operation("demo", "/fields/rewardAmount", False)], previous=updated
        )
    assert updated[-1]["updateDataModel"]["value"]["fields"]["rewardAmount"] == 15
