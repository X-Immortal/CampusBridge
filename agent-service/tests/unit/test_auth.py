from dataclasses import FrozenInstanceError

import jwt
import pytest
from support import JWT_SECRET, access_token

from campusbridge_agent.auth import authenticate
from campusbridge_agent.clients.generated.models.user_view_role import UserViewRole


def test_valid_jwt_creates_immutable_runtime_context():
    token = access_token(verified=False)
    context = authenticate(token, JWT_SECRET, "trace-test")
    assert context.role is UserViewRole.USER
    assert (context.user_id, context.verified) == (101, False)
    assert (context.session_id, context.trace_id, context.thread_id) == (
        "test-session",
        "trace-test",
        None,
    )
    assert token not in repr(context)
    with pytest.raises(FrozenInstanceError):
        context.user_id = 102


@pytest.mark.parametrize(
    ("token", "error"),
    [
        (access_token(role="UNKNOWN"), jwt.InvalidTokenError),
        (access_token(user_id=0), jwt.InvalidTokenError),
        (access_token(user_id=2**63), jwt.InvalidTokenError),
        (access_token(sid=""), jwt.InvalidTokenError),
        (access_token(verified="false"), jwt.InvalidTokenError),
        (access_token(seconds=-1), jwt.ExpiredSignatureError),
        (access_token(secret="x" * 32), jwt.InvalidSignatureError),
        ("not-a-token", jwt.InvalidTokenError),
    ],
)
def test_rejects_invalid_jwt(token, error):
    with pytest.raises(error):
        authenticate(token, JWT_SECRET, "trace-test")
