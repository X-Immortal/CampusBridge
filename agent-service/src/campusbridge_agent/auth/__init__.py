import jwt

from campusbridge_agent.clients.generated.models.user_view_role import UserViewRole
from campusbridge_agent.runtime import AgentRuntimeContext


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
