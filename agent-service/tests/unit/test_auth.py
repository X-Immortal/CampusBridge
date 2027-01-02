from dataclasses import FrozenInstanceError
from uuid import UUID

import jwt
import pytest
from support import JWT_SECRET, OfflineSettings, access_token, business_id

from campusbridge_agent.auth import authenticate
from campusbridge_agent.clients.generated.models.user_view_role import UserViewRole


def test_database_credentials_are_hidden_in_settings_output():
    settings = OfflineSettings.model_validate(
        {
            "agent_database_url": "postgresql://test:test-only-password@localhost/demo",
            "jwt_secret": JWT_SECRET,
        }
    )
    assert settings.agent_database_url.get_secret_value().path == "/demo"
    for output in (
        str(settings),
        repr(settings),
        str(settings.model_dump()),
        settings.model_dump_json(),
    ):
        assert "test-only-password" not in output
        assert JWT_SECRET not in output


def test_valid_jwt_creates_immutable_runtime_context():
    token = access_token(verified=False)
    context = authenticate(token, JWT_SECRET, "trace-test")
    assert context.role is UserViewRole.USER
    assert (context.user_id, context.verified) == (UUID(business_id(101)), False)
    assert (context.session_id, context.trace_id, context.thread_id) == (
        "test-session",
        "trace-test",
        None,
    )
    assert token not in repr(context)
    with pytest.raises(FrozenInstanceError):
        context.__setattr__("user_id", UUID(business_id(102)))


@pytest.mark.parametrize(
    ("token", "error"),
    [
        (access_token(role="UNKNOWN"), jwt.InvalidTokenError),
        (access_token(user_id="101"), jwt.InvalidTokenError),
        (access_token(user_id=business_id(101).replace("-", "")), jwt.InvalidTokenError),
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
