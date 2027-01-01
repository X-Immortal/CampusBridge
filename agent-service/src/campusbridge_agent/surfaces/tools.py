from collections.abc import Awaitable
from typing import Annotated

from langchain.tools import tool
from langchain_core.tools import BaseTool, ToolException
from pydantic import JsonValue, StringConstraints

from campusbridge_agent.errors import AgentError
from campusbridge_agent.runtime import AgentToolRuntime
from campusbridge_agent.schemas import Identifier, JsonObject, PositiveId
from campusbridge_agent.surfaces.service import Canvas, CanvasSummary, CanvasTitle, SurfaceService
from campusbridge_agent.ui.catalog import AgentComponents
from campusbridge_agent.ui.operations import component_update, emit_surface, patch_operation

Pointer = Annotated[str, StringConstraints(pattern=r"^(?:/(?:[^~]|~[01])*)?$", max_length=300)]


async def _result(
    request: Awaitable[Canvas], *, publish: bool = False, changes: list[JsonObject] | None = None
) -> JsonObject:
    try:
        canvas = await request
    except AgentError as exc:
        raise ToolException(f"{exc.code}：{exc.message}") from exc
    except ValueError as exc:
        raise ToolException(str(exc)) from exc
    operations = canvas.snapshot() if changes is None else changes
    if publish:
        await emit_surface(
            canvas.surface_id,
            operations,
            presentation="canvas",
            title=canvas.title,
            summary=canvas.summary,
            open=canvas.open,
            revision=canvas.revision,
            baseRevision=canvas.revision - 1 if changes is not None else None,
        )
    return {
        "surfaceId": canvas.surface_id,
        "title": canvas.title,
        "summary": canvas.summary,
        "revision": canvas.revision,
        "open": canvas.open,
        "operations": [*operations],
    }


def surface_tools(service: SurfaceService) -> list[BaseTool]:
    @tool
    async def show_ui(
        surface_id: Identifier,
        components: AgentComponents,
        data_model: JsonObject,
        runtime: AgentToolRuntime,
    ) -> str:
        """生成列表、比较或表单。组件平铺，根为 root。将工具返回的界面链接单独成段放在回复中。"""
        assert runtime.context.thread_id
        try:
            snapshot = await service.create_inline(
                runtime.context.thread_id, surface_id, components, data_model
            )
        except ValueError as exc:
            raise ToolException(str(exc)) from exc
        await emit_surface(snapshot.surface_id, snapshot.snapshot(), presentation="inline")
        return (
            "已生成界面。在本轮回复中单独成段写入 "
            f"[查看结果](cb://surface/{snapshot.surface_id})，可替换链接文字。"
        )

    @tool
    async def list_canvases(runtime: AgentToolRuntime) -> JsonObject:
        """列出本次会话中所有画布的编号、标题、摘要、修订号和打开状态，包含已关闭的画布。"""
        assert runtime.context.thread_id
        items = await service.list_canvases(runtime.context.thread_id)
        return {"canvases": [item.model_dump(mode="json", by_alias=True) for item in items]}

    @tool
    async def open_canvas(
        surface_id: Identifier,
        runtime: AgentToolRuntime,
        components: AgentComponents | None = None,
        data_model: JsonObject | None = None,
        title: CanvasTitle | None = None,
        summary: CanvasSummary | None = None,
    ) -> JsonObject:
        """新建画布须提供 surface_id、title、概括用途和主要内容的 summary、components，可给初始 data_model。打开或切换已有画布只传 surface_id。"""
        assert runtime.context.thread_id
        return await _result(
            service.open_canvas(
                runtime.context.thread_id,
                surface_id,
                components,
                data_model,
                title=title,
                summary=summary,
            ),
            publish=True,
        )

    @tool
    async def get_canvas(surface_id: Identifier, runtime: AgentToolRuntime) -> JsonObject:
        """查询指定 Canvas 最新的组件、绑定数据、修订号和打开状态。"""
        assert runtime.context.thread_id
        return await _result(service.get_canvas(runtime.context.thread_id, surface_id))

    @tool
    async def update_canvas(
        surface_id: Identifier,
        revision: PositiveId,
        runtime: AgentToolRuntime,
        data_path: Pointer | None = None,
        value: JsonValue = None,
        components: AgentComponents | None = None,
        title: CanvasTitle | None = None,
        summary: CanvasSummary | None = None,
    ) -> JsonObject:
        """按所见 revision 局部修改 Canvas。components 指定变动的组件。
        data_path 按 JSON Pointer 定位字段，提供 value 写入，省略 value 删除。可单独或同时修改标题 title 和摘要 summary。
        """
        assert runtime.context.thread_id
        changes: list[JsonObject] = []
        if components:
            changes.append(component_update(surface_id, components))
        if data_path is not None:
            changes.append(
                patch_operation(surface_id, "" if data_path == "/" else data_path, value)
            )
        if not changes and title is None and summary is None:
            raise ToolException("请指定要修改的字段、组件、标题或摘要。")
        return await _result(
            service.update_canvas(
                runtime.context.thread_id,
                surface_id,
                revision,
                operations=changes,
                title=title,
                summary=summary,
            ),
            publish=True,
            changes=changes,
        )

    tools = [show_ui, list_canvases, open_canvas, get_canvas, update_canvas]
    for item in tools:
        item.handle_tool_error = True
    return tools
