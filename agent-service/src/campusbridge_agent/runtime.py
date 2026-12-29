import asyncio
from collections.abc import Sequence
from dataclasses import dataclass, field
from typing import TYPE_CHECKING

from langchain_core.messages import BaseMessage, HumanMessage
from pydantic import InstanceOf
from pydantic.json_schema import SkipJsonSchema

from campusbridge_agent.clients.generated.models.user_view_role import UserViewRole
from campusbridge_agent.schemas import AssistantSettings, JsonObject

if TYPE_CHECKING:
    from campusbridge_agent.harness.state import ApprovalDecision, ApprovalDetail
    from campusbridge_agent.ui.canvas import Canvas, CanvasEdit


@dataclass(slots=True)
class RunState:
    approvals: dict[str, "ApprovalDetail"] = field(default_factory=dict)
    decision: "ApprovalDecision | None" = None
    inbox: list[HumanMessage] = field(default_factory=list)
    input_lock: asyncio.Lock = field(default_factory=asyncio.Lock)
    accepting: bool = True
    stopping: bool = False
    continuing: bool = False
    write_started: bool = False
    user_texts: list[str] = field(default_factory=list, repr=False)
    inline_ids: set[str] = field(default_factory=set)
    canvas_edits: list["CanvasEdit"] = field(default_factory=list)
    canvas_writes: dict[str, "Canvas"] = field(default_factory=dict)
    memory: JsonObject | None = None
    questions: dict[str, JsonObject] = field(default_factory=dict)
    authentication_required: bool = False

    def acknowledge(self, messages: Sequence[BaseMessage]) -> None:
        if self.inbox:
            recorded = {message.id for message in messages}
            self.inbox = [m for m in self.inbox if m.id not in recorded]

    def add_text(self, text: str) -> None:
        self.user_texts.append(text)
        self.memory = None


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
    settings: AssistantSettings = field(default_factory=AssistantSettings)
    run: SkipJsonSchema[InstanceOf[RunState]] = field(
        default_factory=RunState, compare=False, repr=False
    )
