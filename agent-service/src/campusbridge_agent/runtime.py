import asyncio
from collections.abc import Sequence
from dataclasses import dataclass, field
from typing import TYPE_CHECKING, Literal

from langchain_core.messages import BaseMessage, HumanMessage
from pydantic import ConfigDict, Field, InstanceOf
from pydantic.json_schema import SkipJsonSchema

from campusbridge_agent.clients.generated.models.task_draft_view import TaskDraftView
from campusbridge_agent.clients.generated.models.user_view_role import UserViewRole
from campusbridge_agent.schemas import (
    ApiModel,
    AssistantSettings,
    JsonObject,
    ThreadReferences,
    ViewedRecords,
)

if TYPE_CHECKING:
    from campusbridge_agent.ui.canvas import Canvas, CanvasEdit


class TurnReferences(ApiModel):
    """Business records seen or selected during a request and its synchronous replies."""

    model_config = ConfigDict(frozen=True)

    viewed: ThreadReferences = Field(default_factory=ThreadReferences)
    selection: ViewedRecords = Field(default_factory=ViewedRecords)

    def resume(self, current: ThreadReferences) -> "TurnReferences":
        # A lookup before the question may be the first time a record was shown.
        return TurnReferences(
            viewed=self.viewed.with_fallback(current, resume=True),
            selection=self.selection,
        )


@dataclass(slots=True)
class RunState:
    refs: TurnReferences = field(default_factory=TurnReferences)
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
    draft_creation_uncertain: bool = False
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
    approved_id: str | None = None
    decision: Literal["approve", "reject"] | None = None
    write_retry_count: int = 0
    approved_draft: SkipJsonSchema[InstanceOf[TaskDraftView] | None] = field(
        default=None, repr=False
    )
    settings: AssistantSettings = field(default_factory=AssistantSettings)
    run: SkipJsonSchema[InstanceOf[RunState]] = field(
        default_factory=RunState, compare=False, repr=False
    )

    @property
    def refs(self) -> TurnReferences:
        return self.run.refs
