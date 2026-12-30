import json
from pathlib import Path
from unittest.mock import Mock

import pytest
from a2ui.core.basic_catalog.v0_9 import BasicCatalog
from a2ui.core.resolution.data_context import DataContext
from a2ui.utils.renderer_state import RendererState
from langchain_core.utils.function_calling import convert_to_openai_tool

from campusbridge_agent.api.inputs import UserAction
from campusbridge_agent.canvas.tools import canvas_tools
from campusbridge_agent.ui import catalog
from campusbridge_agent.ui.operations import (
    Operations,
    commit_surface,
    component_update,
    patch_operation,
    surface_operations,
)
from campusbridge_agent.ui.tools import show_ui


def render(components, data=None):
    return commit_surface("demo", surface_operations("demo", components, data or {}))


def test_client_and_model_tools_share_the_sdk_catalog():
    path = Path(catalog.__file__).with_name("campus_catalog.json")
    exported = json.loads(path.read_text())
    assert exported == catalog.CAMPUS.to_json()
    allowed = set(exported["components"])
    assert {"Column", "List", "Text", "TextField", "Button"} <= allowed
    assert allowed <= set(BasicCatalog().components)
    schemas = {
        tool.name: convert_to_openai_tool(tool)["function"]["parameters"]
        for tool in [show_ui, *canvas_tools(Mock())]
    }
    assert set(schemas["get_canvas"]["properties"]) == {"surface_id"}
    assert set(schemas["update_canvas"]["required"]) == {"surface_id", "revision"}
    for name in ("show_ui", "open_canvas", "update_canvas"):
        schema = schemas[name]["properties"]["components"]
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
        [{"id": "root", "component": "TextField", "value": 123}],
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


def test_catalog_checks_functions_and_accepts_dynamic_event_context():
    def button(action):
        return [
            {"id": "root", "component": "Button", "action": action, "child": "caption"},
            {"id": "caption", "component": "Text", "text": "查看凭证"},
        ]

    with pytest.raises(ValueError):
        render(button({"functionCall": {"call": "unknown", "args": {}}}))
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
        {
            "id": "editor",
            "component": "Slider",
            "label": "报酬",
            "min": 0,
            "max": 50,
            "value": {"path": "/fields/rewardAmount"},
        },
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
    remove = patch_operation("demo", "/fields/rewardAmount", None)
    assert "value" not in remove["updateDataModel"]
    cleared = commit_surface("demo", [remove], previous=updated)
    assert "rewardAmount" not in cleared[-1]["updateDataModel"]["value"]["fields"]
    assert updated[-1]["updateDataModel"]["value"]["fields"]["rewardAmount"] == 15
