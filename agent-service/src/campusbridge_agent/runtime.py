from dataclasses import dataclass, field
from typing import Literal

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


@dataclass(slots=True)
class RunState:
    memory: JsonObject | None = None
    questions: dict[str, JsonObject] = field(default_factory=dict)
    draft_write_uncertain: bool = False
    authentication_required: bool = False


class TurnReferences(ApiModel):
    """References for one user request, including any clarification replies."""

    model_config = ConfigDict(frozen=True)

    viewed: ThreadReferences = Field(default_factory=ThreadReferences)
    selection: ViewedRecords = Field(default_factory=ViewedRecords)

    def resume(self, current: ThreadReferences) -> "TurnReferences":
        # A lookup before the question may be the first time a record was shown.
        return TurnReferences(
            viewed=self.viewed.with_fallback(current, resume=True),
            selection=self.selection,
        )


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
    user_text: str | None = field(default=None, repr=False)
    approved_id: str | None = None
    decision: Literal["approve", "reject"] | None = None
    write_retry_count: int = 0
    approved_draft: SkipJsonSchema[InstanceOf[TaskDraftView] | None] = field(
        default=None, repr=False
    )
    settings: AssistantSettings = field(default_factory=AssistantSettings)
    refs: TurnReferences = field(default_factory=TurnReferences)
    run: RunState = field(default_factory=RunState, compare=False, repr=False)
