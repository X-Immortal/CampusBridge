from dataclasses import dataclass, field, replace

from pydantic import InstanceOf
from pydantic.json_schema import SkipJsonSchema

from campusbridge_agent.clients.generated.models.task_draft_view import TaskDraftView
from campusbridge_agent.clients.generated.models.user_view_role import UserViewRole
from campusbridge_agent.schemas import JsonObject, ThreadReferences, ViewedRecords


@dataclass(slots=True)
class RunState:
    memory: JsonObject | None = None
    draft_write_uncertain: bool = False
    authentication_required: bool = False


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
    write_retry_count: int = 0
    approved_draft: SkipJsonSchema[InstanceOf[TaskDraftView] | None] = field(
        default=None, repr=False
    )
    previous: ThreadReferences = field(default_factory=ThreadReferences)
    selection: ViewedRecords = field(default_factory=ViewedRecords)
    native_proof_id: int | None = None
    run: RunState = field(default_factory=RunState, compare=False, repr=False)

    @property
    def viewed(self) -> ViewedRecords:
        """Keep the version seen before this run, scoped to the selected record."""
        selected = self.selection
        previous = self.previous
        same_task = selected.task_id in (None, previous.task_id)
        same_draft = selected.draft_id in (None, previous.draft_id)
        return ViewedRecords(
            task_id=selected.task_id or previous.task_id,
            terms_version=selected.terms_version or (previous.terms_version if same_task else None),
            proof_id=selected.proof_id or (previous.proof_id if same_task else None),
            draft_id=selected.draft_id or previous.draft_id,
            draft_version=selected.draft_version
            or (previous.draft_version if same_draft else None),
            application_id=selected.application_id,
            negotiation_id=selected.negotiation_id,
        )

    def select(self, selection: ViewedRecords) -> "AgentRuntimeContext":
        native_proof = (
            self.native_proof_id if selection.task_id in (None, self.previous.task_id) else None
        )
        return replace(
            self, selection=selection, native_proof_id=selection.proof_id or native_proof
        )
