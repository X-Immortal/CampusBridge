"""Keep the editable surface separate from the published business record."""

import json
from typing import TypedDict

from a2ui.core.schema.v0_9.client_to_server import A2uiClientDataModel
from a2ui.core.state.data_model import DataModel
from pydantic import JsonValue

from campusbridge_agent.errors import AgentErrorCode, ApiError
from campusbridge_agent.schemas import ApiModel, JsonObject
from campusbridge_agent.ui.operations import (
    Operation,
    check_component_data,
    commit_surface,
    emit_surface,
    patch_operation,
)


class Canvas(TypedDict):
    operations: list[JsonObject]
    revision: int
    open: bool
    conflicts: JsonObject


def merge_canvases(current: dict[str, Canvas], changes: dict[str, Canvas]) -> dict[str, Canvas]:
    # LangGraph collects parallel outputs in tool order, which can differ from
    # the order in which the tools read and revised the same surface.
    return current | {
        key: canvas
        for key, canvas in changes.items()
        if key not in current or canvas["revision"] > current[key]["revision"]
    }


class CanvasDetail(ApiModel):
    surface_id: str
    operations: list[Operation]
    revision: int
    open: bool
    conflicts: JsonObject


class CanvasEdit(ApiModel):
    surface_id: str
    base: JsonObject
    data: JsonObject

    @property
    def changed(self) -> bool:
        return not _same_value(self.base, self.data)


def canvas_data(canvas: Canvas) -> JsonObject:
    update = canvas["operations"][-1]["updateDataModel"]
    assert isinstance(update, dict) and isinstance(update["value"], dict)
    return update["value"]


def canvas_edits(
    current: dict[str, Canvas],
    data_model: A2uiClientDataModel | None,
    revisions: dict[str, int],
) -> list[CanvasEdit]:
    edits = []
    if data_model is None:
        return edits
    for key, posted in data_model.surfaces.items():
        canvas = current.get(key)
        if not canvas or not canvas["open"]:
            raise ApiError(AgentErrorCode.BUSINESS_CONFLICT, "编辑区已关闭或不存在")
        revision = canvas["revision"]
        base = canvas_data(canvas)
        if _same_value(base, posted):
            # Returning to the last saved value supersedes an earlier queued edit.
            edits.append(CanvasEdit(surface_id=key, base=base, data=base))
            continue
        if revisions.get(key, 1) != revision:
            raise ApiError(
                AgentErrorCode.BUSINESS_CONFLICT, "编辑区已更新，请保留本地修改并核对最新内容"
            )
        update = canvas["operations"][1]["updateComponents"]
        assert isinstance(update, dict) and isinstance(update["components"], list)
        try:
            check_component_data(update["components"], DataModel(posted))
        except ValueError as exc:
            raise ApiError(AgentErrorCode.VALIDATION_FAILED, "编辑数据与界面字段不匹配") from exc
        edits.append(CanvasEdit(surface_id=key, base=base, data=posted))
    return edits


def _same_value(left: JsonValue, right: JsonValue) -> bool:
    # Python compares True equal to 1, including inside lists and dictionaries.
    return json.dumps(left, sort_keys=True) == json.dumps(right, sort_keys=True)


def _same_field(left: JsonObject, right: JsonObject, key: str) -> bool:
    return (key in left) == (key in right) and _same_value(left.get(key), right.get(key))


def _merge_edits(
    base: JsonObject, edited: JsonObject, latest: JsonObject, conflicts: JsonObject, path: str = ""
) -> JsonObject:
    """Merge an edit accepted during a model step with the result of that same step."""
    output = latest.copy()
    for key in base.keys() | edited.keys():
        if _same_field(base, edited, key) or _same_field(latest, edited, key):
            continue
        field = path + "/" + key.replace("~", "~0").replace("/", "~1")
        original, user, assistant = base.get(key), edited.get(key), latest.get(key)
        if isinstance(user, dict) and isinstance(original, dict) and isinstance(assistant, dict):
            output[key] = _merge_edits(original, user, assistant, conflicts, field)
            continue
        if not _same_field(base, latest, key):
            conflicts[field] = {"user": user, "assistant": assistant}
        if key in edited:
            output[key] = user
        else:
            output.pop(key, None)
    return output


def apply_edit(canvas: Canvas, edit: CanvasEdit) -> Canvas:
    conflicts = canvas["conflicts"].copy()
    data = _merge_edits(edit.base, edit.data, canvas_data(canvas), conflicts)
    operations = commit_surface(
        edit.surface_id, [patch_operation(edit.surface_id, "", data)], previous=canvas["operations"]
    )
    return Canvas(
        operations=operations, revision=canvas["revision"] + 1, open=True, conflicts=conflicts
    )


async def emit_canvas(
    surface_id: str, canvas: Canvas, changes: list[JsonObject] | None = None
) -> None:
    revision = canvas["revision"]
    await emit_surface(
        surface_id,
        changes or canvas["operations"],
        presentation="canvas",
        revision=revision,
        baseRevision=revision - 1 if changes else None,
        conflicts=canvas["conflicts"],
    )
