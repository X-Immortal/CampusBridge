import asyncio
from dataclasses import dataclass, field
from typing import TYPE_CHECKING, Literal

from ag_ui.core import RunAgentInput
from deepagents import DeepAgentState
from langchain.agents.middleware.types import AgentState, InputAgentState, OutputAgentState
from langchain.tools import ToolRuntime
from langchain_core.messages import HumanMessage
from langgraph.types import Interrupt
from pydantic import InstanceOf
from pydantic.json_schema import SkipJsonSchema

from campusbridge_agent.clients.generated.models.user_view_role import UserViewRole
from campusbridge_agent.errors import AgentErrorCode

if TYPE_CHECKING:
    # LangGraph publishes graph.state under a namespace package without a local py.typed.
    from langgraph.graph.state import CompiledStateGraph  # pyright: ignore[reportMissingTypeStubs]

    from campusbridge_agent.harness.state import ApprovalDecision
    from campusbridge_agent.messages import QuestionCard


type StopReason = Literal[AgentErrorCode.RUN_CANCELLED, AgentErrorCode.AUTHENTICATION_REQUIRED]


@dataclass(slots=True)
class RunState:
    resuming: dict[str, Interrupt] = field(default_factory=dict[str, Interrupt])
    approvals: dict[str, "ApprovalDecision"] = field(default_factory=dict[str, "ApprovalDecision"])
    initial: HumanMessage | None = None
    preceding_inputs: int = 0
    input_lock: asyncio.Lock = field(default_factory=asyncio.Lock)
    accepting: bool = True
    completed: bool = False
    stop_reason: StopReason | None = None
    in_model: bool = False
    surface_ids: set[str] = field(default_factory=set[str])
    questions: dict[str, "QuestionCard"] = field(default_factory=dict[str, "QuestionCard"])

    def complete(self) -> None:
        self.accepting = False
        self.completed = True

    def stop(self, reason: StopReason) -> None:
        self.stop_reason = reason
        self.accepting = False


@dataclass(frozen=True, slots=True)
class AgentRuntimeContext:
    user_id: int
    session_id: str
    role: UserViewRole
    verified: bool
    bearer_token: str = field(repr=False)
    trace_id: str
    thread_id: str | None = None
    run: SkipJsonSchema[InstanceOf[RunState]] = field(
        default_factory=RunState, compare=False, repr=False
    )


@dataclass(frozen=True, slots=True)
class PreparedRun:
    input: RunAgentInput
    context: AgentRuntimeContext
    starts_turn: bool


# create_agent exposes the same state and I/O types across the HTTP, tool and graph boundaries.
type AgentGraph = CompiledStateGraph[
    AgentState, AgentRuntimeContext, InputAgentState, OutputAgentState
]
AgentToolRuntime = ToolRuntime[AgentRuntimeContext, DeepAgentState]
