import asyncio
import gzip
import json

import httpx2
import pytest
from core_data import draft_view, envelope

from campusbridge_agent.clients.business_api import BusinessApi, BusinessApiError
from campusbridge_agent.clients.generated.api.tasks import get_task_draft
from campusbridge_agent.clients.generated.models.error_response_code import ErrorResponseCode
from campusbridge_agent.clients.generated.models.task_category import TaskCategory
from campusbridge_agent.clients.generated.models.task_draft_view import TaskDraftView
from campusbridge_agent.clients.generated.models.user_view_role import UserViewRole
from campusbridge_agent.clients.generated.operations import OPERATIONS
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
                "errors": [{"field": None, "message": "状态冲突"}],
                "meta": {"requestId": "trace-one", "timestamp": "2026-12-12T12:00:00+08:00"},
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
        assert error.errors == [{"field": None, "message": "状态冲突"}]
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


@pytest.mark.parametrize(
    "name,args,response",
    [
        ("delete_task_draft", {"draftId": 42, "draftVersion": 1}, httpx2.Response(204)),
        (
            "confirm_completion",
            {"taskId": 69, "proofId": 7},
            httpx2.Response(200, json=envelope(None)),
        ),
    ],
)
async def test_operations_without_business_data(name, args, response):
    business = BusinessApi("http://business", transport=httpx2.MockTransport(lambda _: response))
    try:
        assert await business.call(None, OPERATIONS[name].invoke(business.client, args)) is None
    finally:
        await business.close()


@pytest.mark.parametrize(
    "name,args,response",
    [
        ("get_pending_task_count", {}, httpx2.Response(200, json=envelope(None))),
        ("get_task_draft", {"draftId": 42}, httpx2.Response(204)),
        (
            "confirm_completion",
            {"taskId": 69, "proofId": 7},
            httpx2.Response(200, json=envelope(7)),
        ),
    ],
)
async def test_unexpected_empty_or_nonempty_response_is_invalid(name, args, response):
    business = BusinessApi("http://business", transport=httpx2.MockTransport(lambda _: response))
    try:
        with pytest.raises(BusinessApiError, match="BUSINESS_API_INVALID_RESPONSE"):
            await business.call(None, OPERATIONS[name].invoke(business.client, args))
    finally:
        await business.close()


@pytest.mark.parametrize("compressed", [False, True])
async def test_success_preserves_required_nullable_fields(compressed):
    payload = json.dumps(envelope(draft_view(42, category="ERRAND", title=None))).encode()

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
        assert draft.id == 42 and draft.category is TaskCategory.ERRAND and draft.title is None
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
