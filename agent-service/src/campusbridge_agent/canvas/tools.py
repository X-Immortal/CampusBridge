from collections.abc import Awaitable
from typing import Annotated

from langchain.tools import ToolRuntime, tool
from langchain_core.tools import BaseTool, ToolException
from pydantic import JsonValue, StringConstraints

from campusbridge_agent.canvas.service import Canvas, CanvasService
from campusbridge_agent.errors import AgentError
from campusbridge_agent.runtime import AgentRuntimeContext
from campusbridge_agent.schemas import Identifier, JsonObject, PositiveId
from campusbridge_agent.ui.catalog import AgentComponents
from campusbridge_agent.ui.operations import component_update, emit_surface, patch_operation

Pointer = Annotated[str, StringConstraints(pattern=r"^(?:/(?:[^~]|~[01])*)?$", max_length=300)]
CanvasRuntime = ToolRuntime[AgentRuntimeContext]


async def _result(
    request: Awaitable[Canvas], *, publish: bool = False, changes: list[JsonObject] | None = None
) -> JsonObject:
    try:
        canvas = await request
    except AgentError as exc:
        raise ToolException(f"{exc.code}：{exc.message}") from exc
    except ValueError as exc:
        raise ToolException(str(exc)) from exc
    operations = changes or canvas.snapshot()
    if publish:
        await emit_surface(
            canvas.surface_id,
            operations,
            presentation="canvas",
            open=canvas.open,
            revision=canvas.revision,
            baseRevision=canvas.revision - 1 if changes else None,
        )
    return {
        "surfaceId": canvas.surface_id,
        "revision": canvas.revision,
        "open": canvas.open,
        "operations": [*operations],
    }


def canvas_tools(service: CanvasService) -> list[BaseTool]:
    @tool
    async def open_canvas(
        surface_id: Identifier,
        runtime: CanvasRuntime,
        components: AgentComponents | None = None,
        data_model: JsonObject | None = None,
    ) -> JsonObject:
        """创建或重新打开 Canvas。新建时提供独立的 surface_id、组件列表和初始数据，重开时只传 surface_id。"""
        context = runtime.context
        assert context.thread_id
        if components:
            if surface_id in context.run.surface_ids:
                raise ToolException("界面编号已使用。重新打开已有 Canvas 时只传 surface_id。")
            context.run.surface_ids.add(surface_id)
        try:
            return await _result(
                service.open(context.thread_id, surface_id, components, data_model), publish=True
            )
        except ToolException:
            if components:
                context.run.surface_ids.discard(surface_id)
            raise

    @tool
    async def get_canvas(surface_id: Identifier, runtime: CanvasRuntime) -> JsonObject:
        """查询指定 Canvas 最新的组件、绑定数据、修订号和打开状态。"""
        assert runtime.context.thread_id
        return await _result(service.get(runtime.context.thread_id, surface_id))

    @tool
    async def update_canvas(
        surface_id: Identifier,
        revision: PositiveId,
        runtime: CanvasRuntime,
        data_path: Pointer | None = None,
        value: JsonValue = None,
        components: AgentComponents | None = None,
    ) -> JsonObject:
        """按所见 revision 局部修改 Canvas。components 指定变动的组件。
        data_path 按 JSON Pointer 定位字段，提供 value 写入，省略 value 删除。可同时修改组件与数据。
        """
        assert runtime.context.thread_id
        changes = []
        if components:
            changes.append(component_update(surface_id, components))
        if data_path is not None:
            changes.append(
                patch_operation(surface_id, "" if data_path == "/" else data_path, value)
            )
        if not changes:
            raise ToolException("请指定修改的字段或组件。")
        return await _result(
            service.update(runtime.context.thread_id, surface_id, revision, operations=changes),
            publish=True,
            changes=changes,
        )

    tools = [open_canvas, get_canvas, update_canvas]
    for item in tools:
        item.handle_tool_error = True
    return tools
