from datetime import UTC, datetime

from langchain.tools import ToolRuntime, tool
from langchain_core.messages import ToolMessage
from langgraph.types import Command
from pydantic import JsonValue

from campusbridge_agent.runtime import AgentRuntimeContext
from campusbridge_agent.schemas import Identifier, JsonObject
from campusbridge_agent.ui.catalog import AgentComponents
from campusbridge_agent.ui.components import Pointer
from campusbridge_agent.ui.operations import (
    compact_surface,
    component_update,
    patch_operation,
    surface_operations,
)


def validate_agent_surface(surface_id: str) -> None:
    if surface_id.startswith("panel_"):
        raise ValueError("Surface identifier is reserved")


def display_result(
    runtime: ToolRuntime[AgentRuntimeContext],
    surface_id: str,
    operations: list[JsonObject],
    content: str,
) -> Command[str]:
    assert runtime.tool_call_id is not None
    metadata = {}
    if surface_id not in runtime.state.get("ui_surfaces", {}):
        metadata = {"surfaceId": surface_id, "createdAt": datetime.now(UTC).isoformat()}
    return Command(
        update={
            "messages": [
                ToolMessage(content, tool_call_id=runtime.tool_call_id, response_metadata=metadata)
            ],
            "ui_surfaces": {surface_id: operations},
        }
    )


@tool
async def show_ui(
    surface_id: Identifier,
    components: AgentComponents,
    data_model: JsonObject,
    runtime: ToolRuntime[AgentRuntimeContext],
) -> Command[str]:
    """展示白名单组件组成的非阻塞界面，组件树使用扁平邻接表与 root 节点。"""
    validate_agent_surface(surface_id)
    operations = surface_operations(surface_id, components, data_model)
    return display_result(runtime, surface_id, operations, "界面已显示")


@tool
async def update_ui(
    surface_id: Identifier,
    data_path: Pointer,
    value: JsonValue,
    runtime: ToolRuntime[AgentRuntimeContext],
    components: AgentComponents | None = None,
) -> Command[str] | str:
    """更新已有界面的 JSON Pointer 数据路径，可同时更新组件。"""
    validate_agent_surface(surface_id)
    existing = runtime.state.get("ui_surfaces", {}).get(surface_id)
    if not existing:
        return "找不到指定界面。"
    change = patch_operation(surface_id, data_path, value)
    changes = [change]
    if components:
        changes.append(component_update(surface_id, components))
    snapshot = compact_surface(surface_id, [*existing, *changes])
    return display_result(runtime, surface_id, snapshot, "界面已更新")
