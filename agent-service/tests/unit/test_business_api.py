import asyncio
import gzip
import json
from uuid import UUID

import httpx2
import pytest
from core_data import draft_view, envelope, error_response
from support import business_id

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
        assert request.url.path == f"/api/v1/task-drafts/{business_id(0)}"
        assert request.headers["Authorization"] == "Bearer test-only-token"
        assert request.headers["X-Trace-Id"] == "trace-one"
        return httpx2.Response(
            400,
            json={
                "code": "VALIDATION_FAILED",
                "message": "请求参数校验失败",
                "errors": [{"field": "draftId", "message": "草稿编号无效"}],
                "meta": {"requestId": "trace-one", "timestamp": "2026-12-12T12:00:00+08:00"},
            },
        )

    context = AgentRuntimeContext(
        UUID(business_id(1)), "session", UserViewRole.USER, True, "test-only-token", "trace-one"
    )
    business = BusinessApi("http://business/", transport=httpx2.MockTransport(respond))
    try:
        with pytest.raises(BusinessApiError) as captured:
            await business.call(
                context,
                get_task_draft.asyncio_detailed(
                    client=business.client, draft_id=UUID(business_id(0))
                ),
            )
        error = captured.value
        assert (error.http_status, error.code, error.message) == (
            400,
            "VALIDATION_FAILED",
            "请求参数校验失败",
        )
        assert error.code is ErrorResponseCode.VALIDATION_FAILED
        assert error.errors == [{"field": "draftId", "message": "草稿编号无效"}]
    finally:
        await business.close()


async def test_shared_pool_keeps_concurrent_request_credentials_separate():
    async def respond(request):
        await asyncio.sleep(0)
        key = request.url.path.rsplit("/", 1)[-1]
        assert request.headers["Authorization"] == f"Bearer access-{key}"
        assert request.headers["X-Trace-Id"] == f"trace-{key}"
        return error_response(401, ErrorResponseCode.AUTHENTICATION_REQUIRED, "请重新登录")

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
        await asyncio.gather(check(UUID(business_id(42))), check(UUID(business_id(43))))
    finally:
        await business.close()


@pytest.mark.parametrize(
    "name,args,response",
    [
        (
            "delete_task_draft",
            {"draftId": business_id(42), "draftVersion": 1},
            httpx2.Response(204),
        ),
        (
            "confirm_completion",
            {"taskId": business_id(69), "proofId": business_id(7)},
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
        ("get_task_draft", {"draftId": business_id(42)}, httpx2.Response(204)),
        (
            "confirm_completion",
            {"taskId": business_id(69), "proofId": business_id(7)},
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
    payload = json.dumps(
        envelope(draft_view(business_id(42), category="ERRAND", title=None))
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
            None,
            get_task_draft.asyncio_detailed(client=business.client, draft_id=UUID(business_id(42))),
        )
        assert isinstance(draft, TaskDraftView)
        assert (
            draft.id == UUID(business_id(42))
            and draft.category is TaskCategory.ERRAND
            and draft.title is None
        )
    finally:
        await business.close()
