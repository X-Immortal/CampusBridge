from dataclasses import dataclass, field

import jwt

from campusbridge_agent.schemas import ViewedRecords


@dataclass(frozen=True, slots=True)
class AgentRuntimeContext:
    user_id: int
    session_id: str
    role: str
    verified: bool
    bearer_token: str = field(repr=False)
    trace_id: str
    thread_id: str | None = None
    run_id: str | None = None
    approved_id: str | None = None
    write_retry_count: int = 0
    approved_draft_fields: dict | None = field(default=None, repr=False)
    viewed: ViewedRecords = field(default_factory=ViewedRecords)
    native_proof_id: int | None = None
    recall_cache: dict = field(default_factory=dict, compare=False, repr=False)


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
    except (TypeError, ValueError) as exc:
        raise jwt.InvalidTokenError("Invalid subject") from exc
    if (
        not 0 < user_id < 2**63
        or not isinstance(claims["sid"], str)
        or not claims["sid"]
        or not isinstance(claims["role"], str)
        or not claims["role"]
        or not isinstance(claims["verified"], bool)
    ):
        raise jwt.InvalidTokenError("Invalid access token claims")
    return AgentRuntimeContext(
        user_id=user_id,
        session_id=claims["sid"],
        role=claims["role"],
        verified=claims["verified"],
        bearer_token=token,
        trace_id=trace_id,
        thread_id=thread_id,
    )
