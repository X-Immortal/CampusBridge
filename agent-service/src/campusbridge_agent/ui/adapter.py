import logging
from collections.abc import AsyncIterator
from datetime import UTC, datetime
from typing import Any

from ag_ui.core import (
    BaseEvent,
    EventType,
    RunAgentInput,
    RunErrorEvent,
    RunFinishedEvent,
    StateDeltaEvent,
    StateSnapshotEvent,
)
from ag_ui_langgraph import LangGraphAgent
from langchain_core.messages import BaseMessage, HumanMessage
from langchain_core.runnables import RunnableConfig
from langgraph.graph.state import CompiledStateGraph
from langgraph.types import StateSnapshot

from campusbridge_agent.errors import AgentErrorCode
from campusbridge_agent.harness.state import ApprovalDecision, ApprovalView, TaskContextView
from campusbridge_agent.runtime import AgentRuntimeContext
from campusbridge_agent.ui.catalog import Delete, SurfaceRef, activity
from campusbridge_agent.ui.surfaces import interrupt_surfaces

# The adapter's exception trace can contain provider request details.
logging.getLogger("ag_ui_langgraph.agent").disabled = True


class CampusUiAgent(LangGraphAgent):
    def __init__(
        self,
        graph: CompiledStateGraph[Any, Any, Any, Any],
        context: AgentRuntimeContext,
        *,
        config: RunnableConfig | None = None,
        internal_user_action: bool = False,
    ) -> None:
        super().__init__(
            name="CampusBridge",
            graph=graph,
            config=config,
            enable_legacy_on_interrupt_event=False,
            emit_interrupt_outcome=True,
            emit_raw_events=False,
            emit_subagent_events=False,
        )
        self.context = context
        self.final_state: StateSnapshot | None = None
        self.internal_user_action = internal_user_action

    def _filter_reserved_input_messages(self, messages: list[BaseMessage]) -> list[BaseMessage]:
        for message in messages:
            if isinstance(message, HumanMessage):
                message.response_metadata.setdefault("createdAt", datetime.now(UTC).isoformat())
                if self.internal_user_action:
                    message.response_metadata["internalUserAction"] = True
        return messages

    def get_stream_kwargs(self, *args: Any, **kwargs: Any) -> dict[str, Any]:
        options = super().get_stream_kwargs(*args, **kwargs)
        options["context"] = self.context
        return options

    async def events(
        self, input: RunAgentInput, snapshot: StateSnapshot
    ) -> AsyncIterator[BaseEvent]:
        previous = public_state(snapshot.values)
        prior_surfaces = {**snapshot.values.get("ui_surfaces", {}), **interrupt_surfaces(snapshot)}
        config: RunnableConfig = {"configurable": {"thread_id": input.thread_id}}

        current = snapshot
        async for event in self.run(input):
            if event.type == EventType.RUN_STARTED:
                yield event
                yield StateSnapshotEvent(snapshot=previous)
                continue
            if isinstance(event, RunErrorEvent):
                auth_error = AgentErrorCode.AUTHENTICATION_REQUIRED in event.message
                yield RunErrorEvent(
                    code=AgentErrorCode.AUTHENTICATION_REQUIRED
                    if auth_error
                    else AgentErrorCode.AGENT_RUN_FAILED,
                    message="请刷新访问令牌" if auth_error else "会话执行失败，请重试",
                    usage=event.usage,
                )
                continue
            if event.type == EventType.STATE_DELTA:
                continue
            if isinstance(event, (StateSnapshotEvent, RunFinishedEvent)):
                if isinstance(event, RunFinishedEvent):
                    current = await self.graph.aget_state(config)
                    self.final_state = current
                    values = current.values
                    surfaces = {**values.get("ui_surfaces", {}), **interrupt_surfaces(current)}
                else:
                    values = event.snapshot
                    surfaces = values.get("ui_surfaces", {})
                public = public_state(values)
                changes = [
                    {"op": "replace", "path": f"/{key}", "value": value}
                    for key, value in public.items()
                    if previous[key] != value
                ]
                if changes:
                    yield StateDeltaEvent.model_validate({"delta": changes})
                previous = public
                for surface_id in prior_surfaces.keys() - surfaces.keys():
                    yield activity(
                        surface_id,
                        [Delete(deleteSurface=SurfaceRef(surfaceId=surface_id)).model_dump()],
                    )
                for surface_id, operations in surfaces.items():
                    if prior_surfaces.get(surface_id) != operations:
                        yield activity(surface_id, operations)
                prior_surfaces = surfaces
                if not isinstance(event, RunFinishedEvent):
                    continue
                outcome = event.outcome
                if outcome and outcome.type == "interrupt":
                    current_interrupts = [
                        item for task in current.tasks for item in task.interrupts
                    ]
                    pending = current.values.get("pending_approval")
                    for item, raw in zip(outcome.interrupts, current_interrupts, strict=False):
                        if pending:
                            reason = raw.value.get("type")
                            if reason in {"authentication_required", "connection_retry"}:
                                item.reason = reason.upper()
                                item.message = raw.value["message"]
                            else:
                                item.reason = "tool_approval"
                                item.message = pending["action_title"]
                            item.tool_call_id = pending["tool_call_id"]
                            item.metadata = {
                                "approvalId": pending["approval_id"],
                                "allowedDecisions": list(ApprovalDecision),
                            }
                            item.response_schema = {
                                "type": "object",
                                "required": ["approvalId", "decisions"],
                                "properties": {
                                    "approvalId": {"const": pending["approval_id"]},
                                    "decisions": {
                                        "type": "array",
                                        "minItems": 1,
                                        "maxItems": 1,
                                        "items": {
                                            "type": "object",
                                            "properties": {
                                                "type": {"enum": list(ApprovalDecision)},
                                            },
                                            "required": ["type"],
                                        },
                                    },
                                },
                            }
                        elif raw.value.get("type") == "ask_user":
                            item.reason = "ask_user"
                            item.message = raw.value["message"]
                            item.metadata = None
                            item.response_schema = None
                if outcome is None:
                    event.outcome = event.__class__.model_validate(
                        {
                            "threadId": input.thread_id,
                            "runId": input.run_id,
                            "outcome": {"type": "success"},
                        }
                    ).outcome
            yield event


def public_state(values: dict[str, Any]) -> dict[str, Any]:
    pending = values.get("pending_approval")
    active = values.get("active_task_context")
    return {
        "activeDraftId": values.get("active_draft_id"),
        "activeDraftVersion": values.get("active_draft_version"),
        "activeTaskContext": TaskContextView.model_validate(active).model_dump(
            by_alias=True, exclude_unset=True
        )
        if active
        else None,
        "pendingApproval": ApprovalView.model_validate(pending).model_dump(by_alias=True)
        if pending
        else None,
    }
