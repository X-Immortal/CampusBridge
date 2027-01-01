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
    TextMessageContentEvent,
    TextMessageEndEvent,
    TextMessageStartEvent,
    ToolCallArgsEvent,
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
from langgraph.types import Command, Interrupt

from campusbridge_agent.errors import AgentErrorCode
from campusbridge_agent.harness.state import ApprovalDecision
from campusbridge_agent.messages import AssistantPhase, MessageContent, MessageMetadata, text_blocks
from campusbridge_agent.runtime import AgentGraph, AgentRuntimeContext
from campusbridge_agent.schemas import ToolStatus
from campusbridge_agent.ui.interrupts import stream_interrupt
from campusbridge_agent.ui.receipts import tool_receipt
from campusbridge_agent.ui.replies import ReplyText

# The adapter's exception trace can contain provider request details.
logging.getLogger("ag_ui_langgraph.agent").disabled = True


class ModelOutput(TypedDict, total=False):
    """Fields read when LangGraph streams a serialized message."""

    usage_metadata: UsageMetadata | None
    content: MessageContent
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
        self._reported_errors: set[str] = set()
        self.reply = ReplyText("")
        self._phase: AssistantPhase | None = None

    def _interrupts_to_agui(self, lg_interrupts: list[Interrupt]) -> list[UiInterrupt]:
        return [stream_interrupt(raw) for raw in lg_interrupts]

    def _build_command_from_agui_resume(
        self, entries: list[ResumeEntry], *, open_interrupts: list[UiInterrupt] | None = None
    ) -> Command[str]:
        # Key even empty replies by ID so LangGraph can target the interrupted task.
        return Command(resume={entry.interrupt_id: entry.payload for entry in entries})

    def get_stream_kwargs(self, *args: Any, **kwargs: Any) -> dict[str, Any]:
        options = super().get_stream_kwargs(*args, **kwargs)
        options["context"] = self.context
        # Persist consumed inputs before inference and tool calls can use them.
        options["durability"] = "sync"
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
        calls: list[ToolCallChunk] | None = None
        if event["event"] == "on_chat_model_start":
            self._phase = None
        elif event["event"] == "on_chat_model_stream":
            chunk: AIMessageChunk | ModelOutput | None = event["data"].get("chunk")
            if isinstance(chunk, dict):
                calls = chunk.get("tool_call_chunks")
                content = chunk.get("content", "")
            else:
                calls = getattr(chunk, "tool_call_chunks", None)
                content = getattr(chunk, "content", "")
            # Responses announces phase in an empty block before the first text delta.
            for phase, _ in text_blocks(content):
                if phase:
                    self._phase = phase
        # Some providers send the first arguments with the tool name. The adapter
        # currently turns that chunk into START alone, losing the opening JSON.
        initial = None
        async for item in super()._handle_single_event(event, state):
            if isinstance(item, TextMessageStartEvent):
                if item.message_id != self.reply.message_id:
                    self.reply = ReplyText(item.message_id)
                item.message_id = self.reply.start(self._phase)
                self._phase = None
            elif isinstance(item, TextMessageContentEvent):
                for part in self.reply.stream(self._phase, item):
                    yield part
                self._phase = None
                continue
            elif isinstance(item, TextMessageEndEvent) and item.message_id == self.reply.message_id:
                item.message_id = self.reply.last_id
            yield item
            if isinstance(item, ToolCallStartEvent) and calls and (args := calls[0].get("args")):
                initial = ToolCallArgsEvent(tool_call_id=item.tool_call_id, delta=args)
            elif isinstance(item, ToolCallArgsEvent):
                initial = None
        if initial:
            yield initial
        # Validation can finish in middleware before on_tool_start. Only inspect
        # this tool node's output when the SDK emitted no result for the error.
        if event["event"] == "on_chain_end" and event["name"] == "tools":
            output: AgentState | None = event["data"].get("output")
            if isinstance(output, dict):
                for msg in output.get("messages", ()):
                    if (
                        isinstance(msg, ToolMessage)
                        and msg.status == ToolStatus.ERROR
                        and msg.tool_call_id not in self._reported_errors
                        and MessageMetadata.of(msg).decision != ApprovalDecision.REJECT
                    ):
                        for result in self._tool_result_events(msg, event):
                            yield result

    def _tool_result_events(
        self, tool_msg: ToolMessage, event: StreamEvent
    ) -> Generator[ProcessedEvents, None, None]:
        # Project before AG-UI serializes multimodal blocks. Keep the graph message intact.
        receipt = tool_msg.model_copy(
            update={"content": tool_receipt(tool_msg, fallback_name=event["name"])}
        )
        # The SDK accepts both LangChain ToolMessage and an untyped legacy variant.
        for item in super()._tool_result_events(receipt, event):  # pyright: ignore[reportUnknownMemberType]
            if isinstance(item, ToolCallResultEvent):
                if tool_msg.status == ToolStatus.ERROR:
                    self._reported_errors.add(tool_msg.tool_call_id)
                item.metadata = {**(item.metadata or {}), "status": tool_msg.status}
            yield item

    async def get_state_and_messages_snapshots(
        self, config: RunnableConfig
    ) -> AsyncGenerator[ProcessedEvents, None]:
        # History is paginated by the thread API. No snapshot is needed to end the stream.
        return
        yield  # Keep the SDK's async generator contract without emitting snapshots.

    async def events(self, input: RunAgentInput) -> AsyncIterator[BaseEvent]:
        async for event in self.run(input):
            if event.type in (
                EventType.STATE_SNAPSHOT,
                EventType.STATE_DELTA,
                EventType.MESSAGES_SNAPSHOT,
            ):
                continue
            if isinstance(event, RunErrorEvent):
                yield RunErrorEvent(
                    code=AgentErrorCode.AGENT_RUN_FAILED,
                    message="会话执行失败，请重试",
                    usage=event.usage,
                )
            elif isinstance(event, CustomEvent) and event.name in {"a2ui-surface", "question"}:
                key = "surfaceId" if event.name == "a2ui-surface" else "questionId"
                yield ActivitySnapshotEvent(
                    message_id=event.value[key], activity_type=event.name, content=event.value
                )
            else:
                yield event
