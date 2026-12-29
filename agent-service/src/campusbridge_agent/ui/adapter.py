import logging
from collections.abc import AsyncIterator
from datetime import UTC, datetime
from typing import Any

from ag_ui.core import (
    ActivitySnapshotEvent,
    BaseEvent,
    CustomEvent,
    EventType,
    ResumeEntry,
    RunAgentInput,
    RunErrorEvent,
    RunFinishedEvent,
    RunFinishedSuccessOutcome,
    StateDeltaEvent,
    StateSnapshotEvent,
)
from ag_ui.core import Interrupt as UiInterrupt
from ag_ui_langgraph import LangGraphAgent
from langchain_core.messages import BaseMessage, HumanMessage
from langchain_core.runnables import RunnableConfig
from langgraph.graph.state import CompiledStateGraph
from langgraph.types import Command, StateSnapshot

from campusbridge_agent.errors import AgentErrorCode
from campusbridge_agent.harness.state import graph_config, public_task
from campusbridge_agent.runtime import AgentRuntimeContext
from campusbridge_agent.schemas import JsonObject
from campusbridge_agent.ui.operations import Delete, SurfaceRef, activity
from campusbridge_agent.ui.surfaces import SurfaceState

# The adapter's exception trace can contain provider request details.
logging.getLogger("ag_ui_langgraph.agent").disabled = True


class CampusUiAgent(LangGraphAgent):
    def __init__(
        self,
        graph: CompiledStateGraph[Any, Any, Any, Any],
        context: AgentRuntimeContext,
        *,
        config: RunnableConfig | None = None,
        metadata: JsonObject | None = None,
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
        self.metadata = metadata

    def _filter_reserved_input_messages(self, messages: list[BaseMessage]) -> list[BaseMessage]:
        for message in messages:
            if isinstance(message, HumanMessage):
                message.response_metadata.setdefault("createdAt", datetime.now(UTC).isoformat())
                if self.metadata:
                    message.response_metadata.update(self.metadata)
        return messages

    def _build_command_from_agui_resume(
        self, entries: list[ResumeEntry], *, open_interrupts: list[UiInterrupt] | None = None
    ) -> Command[str]:
        # Key even empty replies by ID so LangGraph can target the interrupted task.
        return Command(resume={entry.interrupt_id: entry.payload for entry in entries})

    def get_stream_kwargs(self, *args: Any, **kwargs: Any) -> dict[str, Any]:
        options = super().get_stream_kwargs(*args, **kwargs)
        options["context"] = self.context
        if self.context.run.continuing:
            options["input"] = {"messages": []}
        return options

    async def events(
        self, input: RunAgentInput, snapshot: StateSnapshot
    ) -> AsyncIterator[BaseEvent]:
        values = dict(snapshot.values)
        screen = SurfaceState.from_checkpoint(snapshot)
        previous = public_state(values, screen)
        prior_surfaces = screen.operations
        config = graph_config(input.thread_id)

        async for event in self.run(input):
            if event.type == EventType.RUN_STARTED:
                yield event
                yield StateSnapshotEvent(snapshot=previous)
                continue
            if isinstance(event, RunErrorEvent):
                auth_error = self.context.run.authentication_required
                yield RunErrorEvent(
                    code=AgentErrorCode.AUTHENTICATION_REQUIRED
                    if auth_error
                    else AgentErrorCode.AGENT_RUN_FAILED,
                    message="请刷新访问令牌" if auth_error else "会话执行失败，请重试",
                    usage=event.usage,
                )
                continue
            if isinstance(event, CustomEvent) and event.name == "question":
                yield ActivitySnapshotEvent(
                    message_id=event.value["questionId"],
                    activity_type="question",
                    content=event.value,
                )
                continue
            if event.type == EventType.STATE_DELTA:
                continue
            if isinstance(event, (StateSnapshotEvent, RunFinishedEvent)):
                if isinstance(event, RunFinishedEvent):
                    self.final_state = await self.graph.aget_state(config)
                    values = self.final_state.values
                    screen = SurfaceState.from_checkpoint(self.final_state)
                    surfaces = screen.operations
                else:
                    # Node snapshots may omit unchanged fields and all pending interrupts.
                    # Only a complete checkpoint can retire a surface.
                    values.update(event.snapshot)
                    surfaces = prior_surfaces | event.snapshot.get("ui_surfaces", {})
                public = public_state(values, screen)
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
                        [Delete(delete_surface=SurfaceRef(surface_id=surface_id)).payload()],
                    )
                for surface_id, operations in surfaces.items():
                    if prior_surfaces.get(surface_id) != operations:
                        yield activity(surface_id, operations)
                prior_surfaces = surfaces
                if not isinstance(event, RunFinishedEvent):
                    continue
                outcome = event.outcome
                if outcome and outcome.type == "interrupt":
                    screen.describe_outcome(outcome.interrupts)
                    for raw in outcome.interrupts:
                        question = screen.interrupts[raw.id].question
                        if question:
                            yield ActivitySnapshotEvent(
                                message_id=question.question_id,
                                activity_type="question",
                                content=question.model_dump(by_alias=True),
                            )
                elif outcome is None:
                    event.outcome = RunFinishedSuccessOutcome()
            yield event


def public_state(values: dict[str, Any], screen: SurfaceState) -> JsonObject:
    pending = screen.approval
    active = public_task(values.get("active_task_context"))
    return {
        "activeDraftId": values.get("active_draft_id"),
        "activeDraftVersion": values.get("active_draft_version"),
        "activeTaskContext": active.model_dump(by_alias=True, exclude_unset=True)
        if active
        else None,
        "pendingApproval": pending.model_dump(by_alias=True) if pending else None,
    }
