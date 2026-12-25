import json
from datetime import UTC, datetime
from typing import Annotated

from langchain.tools import ToolRuntime, tool
from langchain_core.messages import AIMessage, ToolMessage
from langgraph.types import Command, interrupt
from pydantic import Field, JsonValue

from campusbridge_agent.harness.state import InterruptReason
from campusbridge_agent.runtime import AgentRuntimeContext
from campusbridge_agent.schemas import Identifier, JsonObject, ViewedRecords
from campusbridge_agent.ui.catalog import AgentComponents
from campusbridge_agent.ui.components import Pointer
from campusbridge_agent.ui.operations import (
    compact_surface,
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
    snapshot = compact_surface(surface_id, [*existing, change], replacement=components)
    return display_result(runtime, surface_id, snapshot, "界面已更新")


@tool
async def ask_user(
    surface_id: Identifier,
    prompt: Annotated[str, Field(min_length=1, max_length=500)],
    components: AgentComponents,
    data_model: JsonObject,
    runtime: ToolRuntime[AgentRuntimeContext],
) -> Command[str]:
    """在缺少关键信息时显示澄清表单并等待用户回答。"""
    validate_agent_surface(surface_id)
    message = runtime.state["messages"][-1]
    if isinstance(message, AIMessage) and any(
        call["id"] != runtime.tool_call_id and call["args"].get("surface_id") == surface_id
        for call in message.tool_calls
    ):
        # The graph task ID stays stable when the interrupted tool is resumed.
        assert runtime.execution_info is not None
        surface_id = f"form_{runtime.execution_info.task_id}"
    operations = surface_operations(surface_id, components, data_model)
    response = interrupt(
        {
            "type": InterruptReason.ASK_USER.value,
            "message": prompt,
            "operations": operations,
            "selection": runtime.context.selection.model_dump(
                include=set(ViewedRecords.model_fields), exclude_none=True
            ),
        }
    )
    assert runtime.tool_call_id is not None
    reply = ToolMessage(
        json.dumps(response, ensure_ascii=False),
        tool_call_id=runtime.tool_call_id,
        response_metadata={
            "createdAt": datetime.now(UTC).isoformat(),
            "userReply": response is not None,
        },
    )
    return Command(update={"messages": [reply], "ui_surfaces": {surface_id: []}})
