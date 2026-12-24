from dataclasses import dataclass, field

import jwt
from pydantic import InstanceOf
from pydantic.json_schema import SkipJsonSchema

from campusbridge_agent.clients.generated.models.task_draft_view import TaskDraftView
from campusbridge_agent.clients.generated.models.user_view_role import UserViewRole
from campusbridge_agent.schemas import ThreadReferences, ViewedRecords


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
    write_retry_count: int = 0
    approved_draft: SkipJsonSchema[InstanceOf[TaskDraftView] | None] = field(
        default=None, repr=False
    )
    previous: ThreadReferences = field(default_factory=ThreadReferences)
    selection: ViewedRecords = field(default_factory=ViewedRecords)
    native_proof_id: int | None = None
    recall_cache: dict = field(default_factory=dict, compare=False, repr=False)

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


def authenticate(
    authorization: str, secret: str, trace_id: str, thread_id: str | None = None
) -> AgentRuntimeContext:
    scheme, _, token = authorization.partition(" ")
    if scheme.lower() != "bearer" or not token:
        raise jwt.InvalidTokenError("Bearer access token required")
    claims = jwt.decode(
        token,
        secret,
        algorithms=["HS256"],
        options={"require": ["exp", "sub", "sid", "role", "verified"]},
    )
    try:
        user_id = int(claims["sub"])
        role = UserViewRole(claims["role"])
    except (TypeError, ValueError) as exc:
        raise jwt.InvalidTokenError("Invalid subject or role") from exc
    if (
        not 0 < user_id < 2**63
        or not isinstance(claims["sid"], str)
        or not claims["sid"]
        or not isinstance(claims["verified"], bool)
    ):
        raise jwt.InvalidTokenError("Invalid access token claims")
    return AgentRuntimeContext(
        user_id=user_id,
        session_id=claims["sid"],
        role=role,
        verified=claims["verified"],
        bearer_token=token,
        trace_id=trace_id,
        thread_id=thread_id,
    )
