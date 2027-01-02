from datetime import datetime
from uuid import uuid4

import httpx2
import pytest
from langchain_core.messages import HumanMessage
from langgraph.checkpoint.base import empty_checkpoint
from scripted import PREFIX, create_thread, http_client, run, success, thread_detail
from support import access_token, auth_headers, business_id

from campusbridge_agent.clients.generated.models.error_response import (
    ErrorResponse as CoreErrorResponse,
)
from campusbridge_agent.main import create_app
from campusbridge_agent.models.registry import ModelRegistry


async def test_unconfigured_models_keep_history_available_and_reject_runs_and_clear(app):
    async with http_client(app) as client:
        thread = await create_thread(client)
        mismatch, _ = await run(client, thread, "查询", threadId="different")
        assert mismatch.status_code == 400
        unavailable, _ = await run(client, thread, "查询")
        assert (
            unavailable.status_code == 503 and unavailable.json()["code"] == "SERVICE_UNAVAILABLE"
        )
        clear = await client.delete(f"{PREFIX}/memories", headers=auth_headers())
        assert clear.status_code == 503 and clear.json()["code"] == "SERVICE_UNAVAILABLE"
        detail = await client.get(f"{PREFIX}/threads/{thread}", headers=auth_headers())
        assert detail.json()["data"]["timeline"] == []


@pytest.mark.parametrize("available", [True, False])
async def test_health_reports_optional_business_probe_without_account_credentials(
    settings, available
):
    settings.business_health_check = True

    def respond(request):
        assert request.url.path == "/api/v1/content"
        assert "authorization" not in request.headers
        if available:
            return success({"items": [], "page": 1, "size": 1, "total": 0})
        raise httpx2.ConnectError("offline")

    app = create_app(
        settings, models=ModelRegistry(), business_transport=httpx2.MockTransport(respond)
    )
    async with app.router.lifespan_context(app), http_client(app) as client:
        health = await client.get(f"{PREFIX}/health")
        assert health.is_success
        assert health.json()["data"]["businessService"] is available


async def test_http_error_contract(app):
    async with http_client(app) as client:
        endpoint = f"{PREFIX}/threads"
        headers = auth_headers()
        malformed = await client.post(
            endpoint, content="{", headers={**headers, "Content-Type": "application/json"}
        )
        assert malformed.status_code == 400
        assert malformed.json()["code"] == "INVALID_REQUEST"
        assert malformed.json()["errors"] == []
        invalid = await client.post(endpoint, json={"title": ""}, headers=headers)
        assert invalid.status_code == 400
        assert invalid.json()["code"] == "VALIDATION_FAILED"
        assert invalid.json()["errors"] == [{"field": "title", "message": "长度不符合要求"}]
        query = await client.get(endpoint, params={"size": 0}, headers=headers)
        assert query.json()["errors"] == [{"field": "size", "message": "数值超出允许范围"}]
        method = await client.put(endpoint, headers=headers)
        assert method.status_code == 405
        assert method.json()["code"] == "METHOD_NOT_ALLOWED"
        assert method.headers["Allow"]
        for failure in (malformed, invalid, query, method):
            assert CoreErrorResponse.from_dict(failure.json()).to_dict() == failure.json()
        for response in (malformed, invalid, method, await client.get(endpoint, headers=headers)):
            meta = response.json()["meta"]
            assert meta["requestId"] == response.headers["X-Trace-Id"]
            assert datetime.fromisoformat(meta["timestamp"]).tzinfo is not None


async def test_authenticated_session_directory_and_trace(app):
    async with http_client(app) as client:
        headers = {**auth_headers(), "X-Trace-Id": "directory-test"}
        health = await client.get(f"{PREFIX}/health")
        assert health.json()["data"]["pgvector"]
        denied = await client.get(f"{PREFIX}/threads", headers={"X-Trace-Id": "missing-token"})
        assert denied.status_code == 401
        assert denied.json()["meta"]["requestId"] == "missing-token"
        created = await client.post(
            f"{PREFIX}/threads", json={"title": "测试会话"}, headers=headers
        )
        assert created.status_code == 200
        assert (
            created.headers["X-Trace-Id"] == created.json()["meta"]["requestId"] == "directory-test"
        )
        thread_id = created.json()["data"]["threadId"]
        endpoint = f"{PREFIX}/threads/{thread_id}"
        for call in (client.get, client.delete):
            forbidden = await call(endpoint, headers=auth_headers(business_id(102)))
            assert forbidden.status_code == 404
            assert forbidden.json()["code"] == "RESOURCE_NOT_FOUND"
        other_directory = await client.get(
            f"{PREFIX}/threads", headers=auth_headers(business_id(102))
        )
        assert other_directory.json()["data"]["items"] == []
        visible = await client.get(endpoint, headers=headers)
        assert visible.json()["data"]["title"] == "测试会话"
        assert (await client.delete(endpoint, headers=headers)).status_code == 200
        assert (await client.get(endpoint, headers=headers)).status_code == 404


async def test_thread_title_is_initialized_once_and_only_the_owner_can_rename(agent):
    client, _, _ = agent
    thread = await create_thread(client)
    path = f"{PREFIX}/threads/{thread}"
    await run(client, thread, "帮我看看\n" + "任务" * 70)
    expected = ("帮我看看 " + "任务" * 70)[:120]
    assert (await thread_detail(client, thread))["title"] == expected
    for title in ("   ", "名" * 121):
        invalid = await client.patch(path, headers=auth_headers(), json={"title": title})
        assert invalid.status_code == 400
    change = {"title": "  周末安排  "}
    assert (
        await client.patch(path, headers=auth_headers(business_id(102)), json=change)
    ).status_code == 404
    assert (await thread_detail(client, thread))["title"] == expected
    updated = await client.patch(path, headers=auth_headers(), json=change)
    assert updated.json()["data"]["title"] == "周末安排"
    await run(client, thread, "查看通知")
    assert (await thread_detail(client, thread))["title"] == "周末安排"
    assert (await client.delete(path, headers=auth_headers())).status_code == 200
    assert (await client.patch(path, headers=auth_headers(), json=change)).status_code == 404


async def test_confirmation_mode_belongs_to_the_thread_and_only_its_owner_can_change_it(agent):
    client, _, _ = agent
    headers = auth_headers()
    directory = f"{PREFIX}/threads"
    thread = await create_thread(client, title="原题", confirmImportantActions=False)
    path = f"{directory}/{thread}"
    for bad in [None, 0, 1, "false"]:
        body = {"confirmImportantActions": bad}
        assert (await client.post(directory, headers=headers, json=body)).status_code == 400
        assert (await client.patch(path, headers=headers, json=body)).status_code == 400
    assert (await client.patch(path, headers=headers, json={})).status_code == 400
    change = {"confirmImportantActions": True}
    assert (
        await client.patch(path, headers=auth_headers(business_id(102)), json=change)
    ).status_code == 404
    assert (await thread_detail(client, thread))["confirmImportantActions"] is False
    updated = await client.patch(path, headers=headers, json={"title": "新题"})
    assert updated.json()["data"]["confirmImportantActions"] is False
    updated = await client.patch(path, headers=headers, json=change)
    assert updated.json()["data"]["title"] == "新题"
    assert (await thread_detail(client, thread))["confirmImportantActions"] is True
    assert (await client.delete(path, headers=headers)).status_code == 200
    assert (await client.patch(path, headers=headers, json=change)).status_code == 404


async def test_framework_checkpoint_roundtrip(app):
    database = app.state.services.database
    config = {"configurable": {"thread_id": f"th_{uuid4().hex}", "checkpoint_ns": ""}}
    checkpoint = empty_checkpoint()
    checkpoint["channel_values"] = {
        "messages": [HumanMessage(f"看看[这条](cb://task/{business_id(69)})")]
    }
    checkpoint["channel_versions"] = {"messages": "1"}
    new_config = await database.checkpointer.aput(
        config, checkpoint, {}, checkpoint["channel_versions"]
    )
    actual = await database.checkpointer.aget(new_config)
    assert actual["channel_values"] == checkpoint["channel_values"]


async def test_partial_startup_closes_the_business_client(settings, monkeypatch):
    from campusbridge_agent import main
    from campusbridge_agent.clients.business_api import BusinessApi

    business = BusinessApi("http://business")
    monkeypatch.setattr(main, "BusinessApi", lambda *args, **kwargs: business)

    def fail_tracing(settings):
        raise RuntimeError("tracing unavailable")

    monkeypatch.setattr(main, "Tracing", fail_tracing)

    app = main.create_app(settings)
    with pytest.raises(RuntimeError, match="tracing unavailable"):
        async with app.router.lifespan_context(app):
            pytest.fail("startup should fail")
    assert business.http.is_closed


async def test_route_dependencies_reject_invalid_credentials_and_run_identifiers(app):
    async with http_client(app) as client:
        for authorization in (f"Basic {access_token()}", "Bearer invalid"):
            denied = await client.get(f"{PREFIX}/threads", headers={"Authorization": authorization})
            assert denied.status_code == 401
            assert denied.json()["code"] == "AUTHENTICATION_REQUIRED"
        headers = auth_headers()
        thread_id = await create_thread(client, headers)
        endpoint = f"{PREFIX}/threads/{thread_id}"
        body = {
            "threadId": thread_id,
            "runId": "sample",
            "messages": [{"id": "u", "role": "user", "content": "查看"}],
        }
        invalid = await client.post(
            f"{endpoint}/runs/stream", headers=headers, json={**body, "runId": "bad id"}
        )
        assert invalid.status_code == 400
        for path, payload in (
            ("runs/stream", body),
            ("stop", None),
            ("steer", {"messages": body["messages"]}),
        ):
            for bad in (
                {"Authorization": headers["Authorization"]},
                {**headers, "X-Window-Id": "bad id"},
            ):
                response = await client.post(f"{endpoint}/{path}", headers=bad, json=payload)
                assert response.status_code == 400
                assert response.json()["code"] == "VALIDATION_FAILED"


async def test_thread_creation_accepts_title_and_leaves_references_to_messages(app):
    async with http_client(app) as client:
        response = await client.post(
            f"{PREFIX}/threads", headers=auth_headers(), json={"taskId": business_id(69)}
        )
        assert response.status_code == 400
        assert response.json()["code"] == "VALIDATION_FAILED"
