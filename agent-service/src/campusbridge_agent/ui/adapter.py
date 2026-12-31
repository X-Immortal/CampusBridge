import logging
from collections.abc import AsyncGenerator, AsyncIterator, Generator
from typing import Any, TypedDict

from ag_ui.core import (
    ActivitySnapshotEvent,
    BaseEvent,
    CustomEvent,
    EventType,
    ResumeEntry,
    RunAgentInput,
    RunErrorEvent,
    RunFinishedEvent,
    ToolCallArgsEvent,
    ToolCallEndEvent,
    ToolCallResultEvent,
    ToolCallStartEvent,
)
from ag_ui.core import Interrupt as UiInterrupt
from ag_ui_langgraph.agent import LangGraphAgent, ProcessedEvents  # pyright: ignore[reportMissingTypeStubs]
from ag_ui_langgraph.types import State  # pyright: ignore[reportMissingTypeStubs]
from langchain.agents import AgentState
from langchain_core.messages import AIMessage, AIMessageChunk, ToolCallChunk, ToolMessage
from langchain_core.messages.ai import UsageMetadata
from langchain_core.runnables import RunnableConfig
from langchain_core.runnables.config import merge_configs
from langchain_core.runnables.schema import StreamEvent
from langgraph.constants import TAG_NOSTREAM
from langgraph.types import Command, Interrupt, StateSnapshot

from campusbridge_agent.clients.generated.operations import OPERATIONS
from campusbridge_agent.errors import AgentErrorCode
from campusbridge_agent.harness.state import ApprovalDecision
from campusbridge_agent.runtime import AgentGraph, AgentRuntimeContext
from campusbridge_agent.schemas import ToolStatus
from campusbridge_agent.ui.interrupts import stream_interrupt
from campusbridge_agent.ui.preview import InlinePreview
from campusbridge_agent.ui.receipts import tool_receipt

# The adapter's exception trace can contain provider request details.
logging.getLogger("ag_ui_langgraph.agent").disabled = True


class ModelOutput(TypedDict, total=False):
    """Fields read when LangGraph streams a serialized message."""

    usage_metadata: UsageMetadata | None
    tool_call_chunks: list[ToolCallChunk]


class CampusUiAgent(LangGraphAgent):
    def __init__(
        self,
        graph: AgentGraph,
        context: AgentRuntimeContext,
        *,
        config: RunnableConfig | None = None,
    ) -> None:
        # The SDK annotates the graph without generic arguments, defaulting its context
        # to None. get_stream_kwargs supplies the runtime context for this graph.
        super().__init__(  # pyright: ignore[reportUnknownMemberType]
            name="CampusBridge",
            graph=graph,  # pyright: ignore[reportArgumentType]
            config=merge_configs(graph.config, config),
            enable_legacy_on_interrupt_event=False,
            emit_interrupt_outcome=True,
            emit_raw_events=False,
            emit_subagent_events=False,
        )
        self.context = context
        self.final_state: StateSnapshot | None = None

    def _interrupts_to_agui(self, lg_interrupts: list[Interrupt]) -> list[UiInterrupt]:
        assert self.context.run_id
        return [stream_interrupt(raw, self.context.run_id) for raw in lg_interrupts]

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
        self, event: StreamEvent, state: State
    ) -> AsyncGenerator[ProcessedEvents, None]:
        # ag-ui-langgraph recognizes the legacy internal-call marker only.
        if TAG_NOSTREAM in (event.get("tags") or ()) and event["event"].startswith(
            "on_chat_model_"
        ):
            kind = event["event"]
            if kind in ("on_chat_model_stream", "on_chat_model_end"):
                streamed = kind == "on_chat_model_stream"
                data: AIMessage | ModelOutput | None = event["data"].get(
                    "chunk" if streamed else "output"
                )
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
        handled = False
        async for item in super()._handle_single_event(event, state):
            yield item
            if isinstance(item, ToolCallResultEvent):
                handled = True
            if (
                isinstance(item, ToolCallStartEvent)
                and event.get("event") == "on_chat_model_stream"
            ):
                chunk: AIMessageChunk | ModelOutput | None = event["data"].get("chunk")
                calls = (
                    chunk.get("tool_call_chunks")
                    if isinstance(chunk, dict)
                    else getattr(chunk, "tool_call_chunks", None)
                )
                if calls and (args := calls[0].get("args")):
                    initial = ToolCallArgsEvent(tool_call_id=item.tool_call_id, delta=args)
            elif isinstance(item, ToolCallArgsEvent):
                initial = None
        if initial:
            yield initial
        # Validation can finish in middleware before on_tool_start. Only inspect
        # this tool node's output when the SDK emitted no result for the error.
        if not handled and event["event"] == "on_chain_end" and event["name"] == "tools":
            output: AgentState | None = event["data"].get("output")
            if isinstance(output, dict):
                for msg in output.get("messages", ()):
                    if (
                        isinstance(msg, ToolMessage)
                        and msg.status == ToolStatus.ERROR
                        and msg.name in OPERATIONS
                        and msg.response_metadata.get("decision") != ApprovalDecision.REJECT
                    ):
                        for result in self._tool_result_events(msg, event):
                            yield result

    def _tool_result_events(
        self, tool_msg: ToolMessage, event: StreamEvent
    ) -> Generator[ProcessedEvents, None, None]:
        # Project before AG-UI serializes multimodal blocks. Keep the graph message intact.
        if "userReply" in tool_msg.response_metadata:
            return
        receipt = tool_msg.model_copy(update={"content": tool_receipt(tool_msg)})
        # The SDK accepts both LangChain ToolMessage and an untyped legacy variant.
        yield from super()._tool_result_events(receipt, event)  # pyright: ignore[reportUnknownMemberType]

    async def get_state_and_messages_snapshots(
        self, config: RunnableConfig
    ) -> AsyncGenerator[ProcessedEvents, None]:
        # History is paginated by the thread API. Avoid translating the entire
        # checkpoint into a second copy of the conversation for each SSE stream.
        self.final_state = await self.graph.aget_state(config)  # pyright: ignore[reportUnknownMemberType]
        return
        yield  # Keep the SDK's async generator contract without emitting snapshots.

    async def events(self, input: RunAgentInput) -> AsyncIterator[BaseEvent]:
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
            elif isinstance(event, ToolCallEndEvent):
                previews.pop(event.tool_call_id, None)
            if event.type in (
                EventType.STATE_SNAPSHOT,
                EventType.STATE_DELTA,
                EventType.MESSAGES_SNAPSHOT,
            ):
                continue
            if isinstance(event, RunErrorEvent) or (
                isinstance(event, RunFinishedEvent) and self.context.run.authentication_required
            ):
                auth_error = self.context.run.authentication_required
                yield RunErrorEvent(
                    code=AgentErrorCode.AUTHENTICATION_REQUIRED
                    if auth_error
                    else AgentErrorCode.AGENT_RUN_FAILED,
                    message="请刷新访问令牌" if auth_error else "会话执行失败，请重试",
                    usage=event.usage,
                )
            elif isinstance(event, CustomEvent) and event.name in {"a2ui-surface", "question"}:
                key = "surfaceId" if event.name == "a2ui-surface" else "questionId"
                yield ActivitySnapshotEvent(
                    message_id=event.value[key], activity_type=event.name, content=event.value
                )
            else:
                yield event
