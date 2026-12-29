from datetime import UTC, datetime
from typing import Any

from langchain.agents.middleware import AgentMiddleware, hook_config
from langchain_core.messages import AIMessage, BaseMessage, ToolMessage
from langgraph.graph import END, START
from langgraph.graph.state import CompiledStateGraph
from langgraph.runtime import Runtime
from langgraph.types import StateSnapshot

from campusbridge_agent.harness.state import CampusBridgeAgentState, InterruptReason, graph_config
from campusbridge_agent.runtime import AgentRuntimeContext, TurnReferences
from campusbridge_agent.tools.state import reference_updates
from campusbridge_agent.ui.canvas import Canvas, CanvasEdit, apply_edit, emit_canvas


class RunControl(AgentMiddleware[CampusBridgeAgentState, AgentRuntimeContext, Any]):
    @hook_config(can_jump_to=["end"])
    async def abefore_model(
        self, state: CampusBridgeAgentState, runtime: Runtime[AgentRuntimeContext]
    ) -> dict[str, Any] | None:
        context = runtime.context
        assert context
        run = context.run
        run.write_started = False
        run.canvas_writes.clear()
        async with run.input_lock:
            if run.stopping:
                return {"jump_to": "end"}
            run.acknowledge(state["messages"])
            if not run.inbox and not run.canvas_edits:
                return None
            batch = [
                m.model_copy(update={"response_metadata": m.response_metadata.copy()})
                for m in run.inbox
            ]
        updates: dict[str, Any] = {"messages": batch} if batch else {}
        edits = {edit.surface_id: edit for edit in run.canvas_edits}
        run.canvas_edits.clear()
        for message in batch:
            metadata = message.response_metadata
            for entry in metadata.pop("canvasEdits", []):
                edit = CanvasEdit.model_validate(entry)
                edits[edit.surface_id] = edit
            refs = TurnReferences.model_validate(metadata["references"])
            if refs.selection.model_fields_set:
                run.refs = refs
                updates.update(reference_updates(refs.selection))
                if refs.selection.draft_id:
                    updates["active_draft_version"] = refs.viewed.draft_version
            if "userAction" not in metadata and "questionId" not in metadata:
                run.add_text(message.text)
        if edits:
            canvases: dict[str, Canvas] = {}
            for key, edit in edits.items():
                canvas = apply_edit(state.get("canvases", {})[key], edit)
                canvases[key] = canvas
                await emit_canvas(key, canvas, [canvas["operations"][-1]])
            updates["canvases"] = canvases
        return updates

    @hook_config(can_jump_to=["model", "end"])
    async def aafter_model(
        self, state: CampusBridgeAgentState, runtime: Runtime[AgentRuntimeContext]
    ) -> dict[str, Any] | None:
        context = runtime.context
        assert context
        run = context.run
        message = state["messages"][-1]
        if not isinstance(message, AIMessage) or message.tool_calls:
            return None
        async with run.input_lock:
            if run.stopping:
                return {"jump_to": "end"}
            run.acknowledge(state["messages"])
            if run.inbox:
                return {"jump_to": "model"}
            run.accepting = False
        return None


async def close_incomplete_turn(
    graph: CompiledStateGraph[Any, AgentRuntimeContext, Any, Any],
    thread_id: str,
    partial: AIMessage | None = None,
    *,
    failure: str | None = None,
) -> StateSnapshot:
    """Retain completed work and close interrupted tool calls before a fresh inference."""
    config = graph_config(thread_id)
    snapshot = await graph.aget_state(config)
    if snapshot.interrupts and (
        failure
        or any(item.value["type"] != InterruptReason.ASK_USER for item in snapshot.interrupts)
    ):
        return snapshot
    questions = {item.value["tool_call_id"]: item.value["question"] for item in snapshot.interrupts}
    if snapshot.next:
        await graph.aupdate_state(config, None, as_node=END)
        snapshot = await graph.aget_state(config)
    messages = snapshot.values.get("messages", [])
    last = next(
        (i for i in range(len(messages) - 1, -1, -1) if isinstance(messages[i], AIMessage)), None
    )
    extra: list[BaseMessage] = []
    if last is not None:
        answered = {m.tool_call_id for m in messages[last + 1 :] if isinstance(m, ToolMessage)}
        for call in messages[last].tool_calls:
            if call["id"] in answered:
                continue
            metadata: dict[str, Any] = {"createdAt": datetime.now(UTC).isoformat()}
            if question := questions.get(call["id"]):
                metadata.update(question=question, questionId=question["questionId"])
            extra.append(
                ToolMessage(
                    (f"{failure}。" if failure else "用户已停止本轮。")
                    + "操作未返回结果，涉及写入时先核对最新业务记录。",
                    name=call["name"],
                    tool_call_id=call["id"],
                    status="error",
                    response_metadata=metadata,
                )
            )
    if partial and all(m.id != partial.id for m in messages):
        extra.append(partial)
    if extra:
        await graph.aupdate_state(config, {"messages": extra}, as_node=START)
        await graph.aupdate_state(config, None, as_node=END)
        snapshot = await graph.aget_state(config)
    return snapshot
