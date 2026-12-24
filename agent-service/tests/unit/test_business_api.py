import asyncio
import gzip
import json

import httpx2
import pytest

from campusbridge_agent.clients.business_api import BusinessApi, BusinessApiError
from campusbridge_agent.clients.generated.api.tasks import get_task_draft
from campusbridge_agent.clients.generated.models.error_response_code import ErrorResponseCode
from campusbridge_agent.clients.generated.models.user_view_role import UserViewRole
from campusbridge_agent.runtime import AgentRuntimeContext


async def test_error_translation_and_request_headers():
    async def respond(request):
        assert request.url.path == "/api/v1/task-drafts/42"
        assert request.headers["Authorization"] == "Bearer test-only-token"
        assert request.headers["X-Trace-Id"] == "trace-one"
        return httpx2.Response(
            409,
            json={
                "code": "TASK_STATE_CONFLICT",
                "message": "任务状态已变化",
                "errors": [{"field": "status", "message": "状态冲突"}],
            },
        )

    context = AgentRuntimeContext(
        1, "session", UserViewRole.USER, True, "test-only-token", "trace-one"
    )
    business = BusinessApi("http://business/", transport=httpx2.MockTransport(respond))
    try:
        with pytest.raises(BusinessApiError) as captured:
            await business.call(
                context, get_task_draft.asyncio_detailed(client=business.client, draft_id=42)
            )
        error = captured.value
        assert (error.http_status, error.code, error.message) == (
            409,
            "TASK_STATE_CONFLICT",
            "任务状态已变化",
        )
        assert error.code is ErrorResponseCode.TASK_STATE_CONFLICT
        assert error.errors == [{"field": "status", "message": "状态冲突"}]
    finally:
        await business.close()


async def test_shared_pool_keeps_concurrent_request_credentials_separate():
    async def respond(request):
        await asyncio.sleep(0)
        key = request.url.path.rsplit("/", 1)[-1]
        assert request.headers["Authorization"] == f"Bearer access-{key}"
        assert request.headers["X-Trace-Id"] == f"trace-{key}"
        return httpx2.Response(401, json={"code": "AUTHENTICATION_REQUIRED"})

    business = BusinessApi("http://business", transport=httpx2.MockTransport(respond))

    async def check(key):
        context = AgentRuntimeContext(
            key, "session", UserViewRole.USER, True, f"access-{key}", f"trace-{key}"
        )
        with pytest.raises(BusinessApiError, match="AUTHENTICATION_REQUIRED"):
            await business.call(
                context, get_task_draft.asyncio_detailed(client=business.client, draft_id=key)
            )

    try:
        await asyncio.gather(check(42), check(43))
    finally:
        await business.close()


async def test_an_empty_verification_is_valid_optional_data():
    from campusbridge_agent.clients.generated.api.verifications import get_my_verification

    business = BusinessApi(
        "http://business",
        transport=httpx2.MockTransport(
            lambda request: httpx2.Response(200, json={"code": "SUCCESS", "data": None}),
        ),
    )
    try:
        context = AgentRuntimeContext(
            1, "session", UserViewRole.USER, False, "test-only-token", "trace-one"
        )
        assert (
            await business.call(
                context, get_my_verification.asyncio_detailed(client=business.client), optional=True
            )
            is None
        )
    finally:
        await business.close()


@pytest.mark.parametrize("compressed", [False, True])
async def test_success_returns_generated_dto_with_optional_null_fields(compressed):
    from campusbridge_agent.clients.generated.models.task_draft_view import TaskDraftView
    from campusbridge_agent.clients.generated.models.task_draft_view_category import (
        TaskDraftViewCategory,
    )
    from campusbridge_agent.clients.generated.types import UNSET

    payload = json.dumps(
        {
            "code": "SUCCESS",
            "data": {"id": 42, "draftVersion": 1, "title": None, "category": "ERRAND"},
        }
    ).encode()

    def respond(request):
        if compressed:
            return httpx2.Response(
                200, content=gzip.compress(payload), headers={"Content-Encoding": "gzip"}
            )
        return httpx2.Response(200, content=payload)

    business = BusinessApi("http://business", transport=httpx2.MockTransport(respond))
    try:
        draft = await business.call(
            None, get_task_draft.asyncio_detailed(client=business.client, draft_id=42)
        )
        assert isinstance(draft, TaskDraftView)
        assert (
            draft.id == 42
            and draft.category is TaskDraftViewCategory.ERRAND
            and draft.title is UNSET
        )
    finally:
        await business.close()


@pytest.mark.parametrize(
    "payload,expected",
    [
        ({"code": "TASK_REFUSED", "message": "暂不可用"}, "TASK_REFUSED"),
        ({"code": "not an error code", "message": {"untrusted": 42}}, "BUSINESS_CONFLICT"),
        ({"errors": "malformed"}, "BUSINESS_CONFLICT"),
    ],
)
async def test_service_error_uses_safe_field_types(payload, expected):
    business = BusinessApi(
        "http://business",
        transport=httpx2.MockTransport(lambda request: httpx2.Response(409, json=payload)),
    )
    try:
        with pytest.raises(BusinessApiError) as captured:
            await business.call(
                None, get_task_draft.asyncio_detailed(client=business.client, draft_id=42)
            )
        assert captured.value.code == expected
        assert isinstance(captured.value.message, str)
        assert captured.value.errors == []
    finally:
        await business.close()
