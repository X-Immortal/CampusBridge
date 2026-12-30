import logging
from collections.abc import AsyncGenerator, AsyncIterator, Generator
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
    ToolCallResultEvent,
    ToolCallStartEvent,
)
from ag_ui.core import Interrupt as UiInterrupt
from ag_ui_langgraph import LangGraphAgent
from ag_ui_langgraph.agent import ProcessedEvents
from langchain.agents import AgentState
from langchain_core.messages import ToolMessage
from langchain_core.runnables import RunnableConfig
from langchain_core.runnables.config import merge_configs
from langgraph.constants import TAG_NOSTREAM
from langgraph.graph.state import CompiledStateGraph
from langgraph.types import Command, StateSnapshot

from campusbridge_agent.errors import AgentErrorCode
from campusbridge_agent.harness.state import graph_config
from campusbridge_agent.runtime import AgentRuntimeContext
from campusbridge_agent.schemas import JsonObject
from campusbridge_agent.ui.interrupts import Interrupts
from campusbridge_agent.ui.preview import InlinePreview
from campusbridge_agent.ui.receipts import tool_receipt

# The adapter's exception trace can contain provider request details.
logging.getLogger("ag_ui_langgraph.agent").disabled = True


class CampusUiAgent(LangGraphAgent):
    def __init__(
        self,
        graph: CompiledStateGraph[Any, Any, Any, Any],
        context: AgentRuntimeContext,
        *,
        config: RunnableConfig | None = None,
    ) -> None:
        super().__init__(
            name="CampusBridge",
            graph=graph,
            config=merge_configs(graph.config, config),
            enable_legacy_on_interrupt_event=False,
            emit_interrupt_outcome=True,
            emit_raw_events=False,
            emit_subagent_events=False,
        )
        self.context = context
        self.final_state: StateSnapshot | None = None

    def _build_command_from_agui_resume(
        self, entries: list[ResumeEntry], *, open_interrupts: list[UiInterrupt] | None = None
    ) -> Command[str]:
        # Key even empty replies by ID so LangGraph can target the interrupted task.
        return Command(resume={entry.interrupt_id: entry.payload for entry in entries})

    def get_stream_kwargs(self, *args: Any, **kwargs: Any) -> dict[str, Any]:
        options = super().get_stream_kwargs(*args, **kwargs)
        options["context"] = self.context
        # New messages and Steer share RunControl's input order. Only resume
        # commands re-enter a suspended tool. Continue starts a fresh model step.
        if not isinstance(options["input"], Command):
            options["input"] = AgentState(messages=[])
        return options

    async def _handle_single_event(
        self, event: Any, state: Any
    ) -> AsyncGenerator[ProcessedEvents, None]:
        # ag-ui-langgraph recognizes the legacy internal-call marker only.
        if TAG_NOSTREAM in (event.get("tags") or ()) and event["event"].startswith(
            "on_chat_model_"
        ):
            kind = event["event"]
            if kind in ("on_chat_model_stream", "on_chat_model_end"):
                streamed = kind == "on_chat_model_stream"
                data = event["data"].get("chunk" if streamed else "output")
                usage = (
                    data.get("usage_metadata")
                    if isinstance(data, dict)
                    else getattr(data, "usage_metadata", None)
                )
                self._record_usage(event, usage, streamed=streamed)
            return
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

    def _tool_result_events(
        self, tool_msg: ToolMessage, event: Any
    ) -> Generator[ProcessedEvents, None, None]:
        # Project before AG-UI serializes multimodal blocks. Keep the graph message intact.
        receipt = tool_msg.model_copy(update={"content": tool_receipt(tool_msg)})
        yield from super()._tool_result_events(receipt, event)

    async def get_state_and_messages_snapshots(
        self, config: RunnableConfig
    ) -> AsyncGenerator[ProcessedEvents, None]:
        # History is paginated by the thread API. Avoid translating the entire
        # checkpoint into a second copy of the conversation for each SSE stream.
        self.final_state = await self.graph.aget_state(config)
        yield StateSnapshotEvent(snapshot=self.get_state_snapshot(self.final_state.values))

    async def events(
        self, input: RunAgentInput, snapshot: StateSnapshot
    ) -> AsyncIterator[BaseEvent]:
        values = dict(snapshot.values)
        history_size = len(values.get("messages", []))
        reported: set[str] = set()
        screen = Interrupts.from_checkpoint(snapshot)
        previous = public_state(screen)
        config = graph_config(input.thread_id)

        previews: dict[str, InlinePreview] = {}
        async for event in self.run(input):
            if isinstance(event, ToolCallStartEvent) and event.tool_call_name == "show_ui":
                previews[event.tool_call_id] = InlinePreview()
            elif isinstance(event, ToolCallArgsEvent) and (
                preview := previews.get(event.tool_call_id)
            ):
                yield event
                if frame := preview.feed(event.delta, self.context.run.surface_ids):
                    yield frame
                continue
            elif isinstance(event, ToolCallResultEvent):
                reported.add(event.tool_call_id)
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
            if event.type in (EventType.STATE_DELTA, EventType.MESSAGES_SNAPSHOT):
                continue
            if isinstance(event, (StateSnapshotEvent, RunFinishedEvent)):
                if isinstance(event, RunFinishedEvent):
                    if self.final_state is None:
                        self.final_state = await self.graph.aget_state(config)
                    values = self.final_state.values
                    screen = Interrupts.from_checkpoint(self.final_state)
                    # Rejections and middleware errors can complete without on_tool_end.
                    for message in values.get("messages", [])[history_size:]:
                        if (
                            isinstance(message, ToolMessage)
                            and message.tool_call_id not in reported
                        ):
                            yield ToolCallResultEvent(
                                tool_call_id=message.tool_call_id,
                                message_id=message.id or message.tool_call_id,
                                content=tool_receipt(message),
                                role="tool",
                            )
                    if self.context.run.authentication_required:
                        yield RunErrorEvent(
                            code=AgentErrorCode.AUTHENTICATION_REQUIRED, message="请刷新访问令牌"
                        )
                        continue
                public = public_state(screen)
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


def public_state(screen: Interrupts) -> JsonObject:
    return {
        "pendingInterrupts": [info.model_dump(by_alias=True) for info in screen.interrupts.values()]
    }
