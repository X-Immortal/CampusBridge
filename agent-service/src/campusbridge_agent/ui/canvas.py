"""Keep the editable surface separate from the published business record."""

import json
from typing import TypedDict

from a2ui.core.schema.v0_9.client_to_server import A2uiClientDataModel
from pydantic import JsonValue

from campusbridge_agent.auth.privacy import strip_credentials
from campusbridge_agent.errors import AgentErrorCode, ApiError
from campusbridge_agent.schemas import ApiModel, JsonObject
from campusbridge_agent.ui.operations import (
    Operation,
    compact_surface,
    emit_surface,
    patch_operation,
)


class Canvas(TypedDict):
    operations: list[JsonObject]
    revision: int
    open: bool
    conflicts: JsonObject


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


def canvas_data(canvas: Canvas) -> JsonObject:
    update = canvas["operations"][-1]["updateDataModel"]
    assert isinstance(update, dict) and isinstance(update["value"], dict)
    return update["value"]


def canvas_edits(
    current: dict[str, Canvas],
    data_model: A2uiClientDataModel | None,
    revisions: dict[str, int],
    bearer_token: str,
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
        if base == posted:
            continue
        if revisions.get(key, 1) != revision:
            raise ApiError(
                AgentErrorCode.BUSINESS_CONFLICT, "编辑区已更新，请保留本地修改并核对最新内容"
            )
        data = json.loads(strip_credentials(json.dumps(posted, ensure_ascii=False), bearer_token))
        try:
            validated = compact_surface(
                key, [*canvas["operations"], patch_operation(key, "", data)]
            )
        except ValueError as exc:
            raise ApiError(AgentErrorCode.VALIDATION_FAILED, "编辑数据与界面字段不匹配") from exc
        edits.append(
            CanvasEdit(
                surface_id=key,
                base=base,
                data=canvas_data({**canvas, "operations": validated}),
            )
        )
    return edits


def _merge_edits(
    base: JsonValue, edited: JsonValue, latest: JsonValue, conflicts: JsonObject, path: str = ""
) -> JsonValue:
    """Merge an edit accepted during a model step with the result of that same step."""
    if edited == base:
        return latest
    if latest == base or latest == edited:
        return edited
    if isinstance(edited, dict) and isinstance(base, dict) and isinstance(latest, dict):
        output = latest.copy()
        for key in base.keys() | edited.keys():
            if key in base and key in edited and edited[key] == base[key]:
                continue
            field = path + "/" + key.replace("~", "~0").replace("/", "~1")
            value = _merge_edits(base.get(key), edited.get(key), latest.get(key), conflicts, field)
            if key in edited:
                output[key] = value
            else:
                output.pop(key, None)
        return output
    conflicts[path] = {"user": edited, "assistant": latest}
    return edited


def apply_edit(canvas: Canvas, edit: CanvasEdit) -> Canvas:
    conflicts = canvas["conflicts"].copy()
    data = _merge_edits(edit.base, edit.data, canvas_data(canvas), conflicts)
    operations = compact_surface(
        edit.surface_id, [*canvas["operations"], patch_operation(edit.surface_id, "", data)]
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
