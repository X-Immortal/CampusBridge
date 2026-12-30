from datetime import UTC, datetime

from langchain.tools import ToolRuntime, tool
from langchain_core.messages import ToolMessage
from langchain_core.tools import ToolException

from campusbridge_agent.runtime import AgentRuntimeContext
from campusbridge_agent.schemas import Identifier, JsonObject
from campusbridge_agent.ui.catalog import AgentComponents
from campusbridge_agent.ui.operations import commit_surface, emit_surface, surface_operations


@tool
async def show_ui(
    surface_id: Identifier,
    components: AgentComponents,
    data_model: JsonObject,
    runtime: ToolRuntime[AgentRuntimeContext],
) -> ToolMessage:
    """在本条回复中展示列表、比较、表单等。使用以 root 为根的扁平组件列表，内容随消息保留。"""
    assert runtime.tool_call_id and runtime.execution_info
    used = runtime.context.run.surface_ids
    if surface_id in used:
        surface_id = f"inline_{runtime.execution_info.task_id}"
    try:
        operations = commit_surface(
            surface_id, surface_operations(surface_id, components, data_model)
        )
    except ValueError as exc:
        raise ToolException(str(exc)) from exc
    used.add(surface_id)
    await emit_surface(surface_id, operations, presentation="inline", building=False)
    return ToolMessage(
        f"已显示界面 {surface_id}",
        tool_call_id=runtime.tool_call_id,
        artifact=operations,
        response_metadata={"surfaceId": surface_id, "createdAt": datetime.now(UTC).isoformat()},
    )


show_ui.handle_tool_error = True
