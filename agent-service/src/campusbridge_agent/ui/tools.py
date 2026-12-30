from datetime import UTC, datetime
from typing import Annotated

from langchain.tools import ToolRuntime, tool
from langchain_core.messages import ToolMessage
from langchain_core.tools import ToolException
from langgraph.types import Command
from pydantic import JsonValue, StringConstraints

from campusbridge_agent.harness.state import CampusBridgeAgentState
from campusbridge_agent.runtime import AgentRuntimeContext
from campusbridge_agent.schemas import Identifier, JsonObject
from campusbridge_agent.ui.canvas import Canvas, emit_canvas
from campusbridge_agent.ui.catalog import AgentComponents
from campusbridge_agent.ui.operations import (
    commit_surface,
    component_update,
    emit_surface,
    patch_operation,
    surface_operations,
)

Pointer = Annotated[str, StringConstraints(pattern=r"^(?:/(?:[^~]|~[01])*)?$", max_length=300)]
UIRuntime = ToolRuntime[AgentRuntimeContext, CampusBridgeAgentState]


def _render(
    surface_id: str, operations: list[JsonObject], *, previous: Canvas | None = None
) -> list[JsonObject]:
    try:
        return commit_surface(
            surface_id, operations, previous=previous["operations"] if previous else None
        )
    except ValueError as exc:
        raise ToolException(str(exc)) from exc


@tool
async def show_ui(
    surface_id: Identifier,
    components: AgentComponents,
    data_model: JsonObject,
    runtime: UIRuntime,
) -> Command[str]:
    """在本条回复中展示列表、比较、表单等。使用以 root 为根的扁平组件列表，内容随消息保留。"""
    assert runtime.tool_call_id and runtime.execution_info
    used = runtime.context.run.inline_ids
    if (
        surface_id in used
        or surface_id in runtime.state.get("canvases", {})
        or surface_id in runtime.context.run.canvas_writes
    ):
        surface_id = f"inline_{runtime.execution_info.task_id}"
    operations = _render(surface_id, surface_operations(surface_id, components, data_model))
    used.add(surface_id)
    result = ToolMessage(
        f"已显示界面 {surface_id}",
        tool_call_id=runtime.tool_call_id,
        artifact=operations,
        response_metadata={"surfaceId": surface_id, "createdAt": datetime.now(UTC).isoformat()},
    )
    await emit_surface(surface_id, operations, presentation="inline", building=False)
    return Command(update={"messages": [result]})


async def _canvas_result(
    runtime: UIRuntime, surface_id: str, canvas: Canvas, changes: list[JsonObject] | None = None
) -> Command[str]:
    assert runtime.tool_call_id
    runtime.context.run.canvas_writes[surface_id] = canvas
    await emit_canvas(surface_id, canvas, changes)
    result = ToolMessage(
        f"编辑区 {surface_id} 已更新，当前修订号 {canvas['revision']}，内容暂存于会话。",
        tool_call_id=runtime.tool_call_id,
    )
    return Command(update={"messages": [result], "canvases": {surface_id: canvas}})


@tool
async def open_canvas(
    surface_id: Identifier,
    runtime: UIRuntime,
    components: AgentComponents | None = None,
    data_model: JsonObject | None = None,
) -> Command[str]:
    """打开独立编辑区。新建时提供组件列表和初始数据，重开已有内容时只传 surface_id。"""
    current = runtime.context.run.canvas_writes.get(surface_id) or runtime.state.get(
        "canvases", {}
    ).get(surface_id)
    if current:
        if components or data_model is not None:
            raise ToolException("该编辑区已有内容。只传编号可重开，修改内容请使用 update_canvas。")
        revision = current["revision"] + int(not current["open"])
        return await _canvas_result(
            runtime, surface_id, {**current, "open": True, "revision": revision}
        )
    if not components or surface_id in runtime.context.run.inline_ids:
        raise ToolException("请为新编辑区提供独立编号和组件。")
    operations = _render(
        surface_id,
        surface_operations(surface_id, components, data_model or {}, presentation="canvas"),
    )
    return await _canvas_result(
        runtime,
        surface_id,
        Canvas(
            operations=operations,
            revision=1,
            open=True,
            conflicts={},
        ),
    )


@tool
async def update_canvas(
    surface_id: Identifier,
    runtime: UIRuntime,
    data_path: Pointer | None = None,
    value: JsonValue = None,
    components: AgentComponents | None = None,
) -> Command[str]:
    """局部更新已打开的编辑区。components 指定变动的组件。
    data_path 用 JSON Pointer 定位字段，提供 value 写入，省略 value 删除该字段。两种更新可以一起提交。
    """
    current = runtime.context.run.canvas_writes.get(surface_id) or runtime.state.get(
        "canvases", {}
    ).get(surface_id)
    if not current or not current["open"]:
        raise ToolException("请先打开要编辑的 Canvas。")
    changes = []
    if components:
        changes.append(component_update(surface_id, components))
    if data_path is not None:
        if data_path == "/":
            data_path = ""
        if any(
            path == data_path
            or path.startswith(data_path + "/")
            or data_path.startswith(path + "/")
            for path in current["conflicts"]
        ):
            raise ToolException("该字段有同时编辑的两个值，请先由用户核对。")
        changes.append(patch_operation(surface_id, data_path, value))
    if not changes:
        raise ToolException("请指定修改的字段或组件。")
    operations = _render(surface_id, changes, previous=current)
    updated = Canvas(
        operations=operations,
        revision=current["revision"] + 1,
        open=True,
        conflicts=current["conflicts"],
    )
    return await _canvas_result(runtime, surface_id, updated, changes)


for ui_tool in (show_ui, open_canvas, update_canvas):
    ui_tool.handle_tool_error = True
