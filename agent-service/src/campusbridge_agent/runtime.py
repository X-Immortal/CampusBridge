import asyncio
from collections.abc import Sequence
from dataclasses import dataclass, field
from typing import TYPE_CHECKING

from deepagents import DeepAgentState
from langchain.agents.middleware.types import AgentState, InputAgentState, OutputAgentState
from langchain.tools import ToolRuntime
from langchain_core.messages import BaseMessage, HumanMessage
from pydantic import InstanceOf
from pydantic.json_schema import SkipJsonSchema

from campusbridge_agent.clients.generated.models.user_view_role import UserViewRole

if TYPE_CHECKING:
    # LangGraph publishes graph.state under a namespace package without a local py.typed.
    from langgraph.graph.state import CompiledStateGraph  # pyright: ignore[reportMissingTypeStubs]

    from campusbridge_agent.harness.state import ApprovalDecision
    from campusbridge_agent.ui.questions import QuestionCard


@dataclass(slots=True)
class RunState:
    approvals: dict[str, "ApprovalDecision | None"] = field(
        default_factory=dict[str, "ApprovalDecision | None"]
    )
    inbox: list[HumanMessage] = field(default_factory=list[HumanMessage])
    input_lock: asyncio.Lock = field(default_factory=asyncio.Lock)
    accepting: bool = True
    stopping: bool = False
    write_started: bool = False
    surface_ids: set[str] = field(default_factory=set[str])
    questions: dict[str, "QuestionCard"] = field(default_factory=dict[str, "QuestionCard"])
    authentication_required: bool = False

    def acknowledge(self, messages: Sequence[BaseMessage]) -> None:
        if self.inbox:
            recorded = {message.id for message in messages}
            self.inbox = [m for m in self.inbox if m.id not in recorded]


@dataclass(frozen=True, slots=True)
class AgentRuntimeContext:
    user_id: int
    session_id: str
    role: UserViewRole
    verified: bool
    bearer_token: str = field(repr=False)
    trace_id: str
    thread_id: str | None = None
    run_id: str | None = None
    run: SkipJsonSchema[InstanceOf[RunState]] = field(
        default_factory=RunState, compare=False, repr=False
    )


# create_agent exposes the same state and I/O types across the HTTP, tool and graph boundaries.
type AgentGraph = CompiledStateGraph[
    AgentState, AgentRuntimeContext, InputAgentState, OutputAgentState
]
AgentToolRuntime = ToolRuntime[AgentRuntimeContext, DeepAgentState]
