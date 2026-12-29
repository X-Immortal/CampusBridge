import logging
from collections.abc import AsyncGenerator, AsyncIterator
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
    ToolCallArgsEvent,
    ToolCallEndEvent,
    ToolCallStartEvent,
)
from ag_ui.core import Interrupt as UiInterrupt
from ag_ui_langgraph import LangGraphAgent
from ag_ui_langgraph.agent import ProcessedEvents
from langchain_core.messages import BaseMessage, HumanMessage
from langchain_core.runnables import RunnableConfig
from langgraph.graph.state import CompiledStateGraph
from langgraph.types import Command, StateSnapshot

from campusbridge_agent.errors import AgentErrorCode
from campusbridge_agent.harness.state import graph_config, public_task
from campusbridge_agent.runtime import AgentRuntimeContext
from campusbridge_agent.schemas import JsonObject
from campusbridge_agent.ui.interrupts import Interrupts
from campusbridge_agent.ui.preview import InlinePreview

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

    async def _handle_single_event(
        self, event: Any, state: Any
    ) -> AsyncGenerator[ProcessedEvents, None]:
        # Some providers send the first arguments with the tool name. The adapter
        # currently turns that chunk into START alone, losing the opening JSON.
        initial = None
        async for item in super()._handle_single_event(event, state):
            yield item
            if (
                isinstance(item, ToolCallStartEvent)
                and event.get("event") == "on_chat_model_stream"
            ):
                chunk = event["data"]["chunk"]
                calls = (
                    chunk.get("tool_call_chunks")
                    if isinstance(chunk, dict)
                    else chunk.tool_call_chunks
                )
                if calls and (args := calls[0].get("args")):
                    initial = ToolCallArgsEvent(tool_call_id=item.tool_call_id, delta=args)
            elif isinstance(item, ToolCallArgsEvent):
                initial = None
        if initial:
            yield initial

    async def events(
        self, input: RunAgentInput, snapshot: StateSnapshot
    ) -> AsyncIterator[BaseEvent]:
        values = dict(snapshot.values)
        screen = Interrupts.from_checkpoint(snapshot)
        previous = public_state(values, screen)
        config = graph_config(input.thread_id)

        previews: dict[str, InlinePreview] = {}
        async for event in self.run(input):
            if isinstance(event, ToolCallStartEvent) and event.tool_call_name == "show_ui":
                previews[event.tool_call_id] = InlinePreview()
            elif isinstance(event, ToolCallArgsEvent) and (
                preview := previews.get(event.tool_call_id)
            ):
                yield event
                if frame := preview.feed(
                    event.delta,
                    self.context.run.inline_ids
                    | self.context.run.canvas_writes.keys()
                    | values.get("canvases", {}).keys(),
                ):
                    yield frame
                continue
            elif isinstance(event, ToolCallEndEvent):
                previews.pop(event.tool_call_id, None)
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
            if isinstance(event, CustomEvent) and event.name == "a2ui-surface":
                yield ActivitySnapshotEvent(
                    message_id=event.value["surfaceId"],
                    activity_type=event.name,
                    content=event.value,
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
                    screen = Interrupts.from_checkpoint(self.final_state)
                else:
                    values.update(event.snapshot)
                public = public_state(values, screen)
                changes = [
                    {"op": "replace", "path": f"/{key}", "value": value}
                    for key, value in public.items()
                    if previous[key] != value
                ]
                if changes:
                    yield StateDeltaEvent.model_validate({"delta": changes})
                previous = public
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


def public_state(values: dict[str, Any], screen: Interrupts) -> JsonObject:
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
