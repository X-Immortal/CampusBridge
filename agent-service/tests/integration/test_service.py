from uuid import uuid4

import pytest
from langchain_core.messages import HumanMessage
from langgraph.checkpoint.base import empty_checkpoint
from scripted import PREFIX, create_thread, http_client
from support import access_token, auth_headers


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
            forbidden = await call(endpoint, headers=auth_headers(102))
            assert forbidden.status_code == 404
            assert forbidden.json()["code"] == "RESOURCE_NOT_FOUND"
        other_directory = await client.get(f"{PREFIX}/threads", headers=auth_headers(102))
        assert other_directory.json()["data"]["items"] == []
        visible = await client.get(endpoint, headers=headers)
        assert visible.json()["data"]["title"] == "测试会话"
        assert (await client.delete(endpoint, headers=headers)).status_code == 200
        assert (await client.get(endpoint, headers=headers)).status_code == 404


async def test_framework_checkpoint_roundtrip(app):
    database = app.state.services.database
    config = {"configurable": {"thread_id": f"th_{uuid4().hex}", "checkpoint_ns": ""}}
    checkpoint = empty_checkpoint()
    checkpoint["channel_values"] = {
        "messages": [
            HumanMessage(
                "看看这条", response_metadata={"references": [{"type": "task", "taskId": 69}]}
            )
        ]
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
        endpoint = f"{PREFIX}/threads/{thread_id}/runs"
        for path, body in (
            ("stream", {"threadId": thread_id, "runId": "bad id", "messages": []}),
            ("bad id/cancel", None),
        ):
            response = await client.post(f"{endpoint}/{path}", headers=headers, json=body)
            assert response.status_code == 400
            assert response.json()["code"] == "VALIDATION_FAILED"


async def test_thread_creation_accepts_title_and_leaves_references_to_messages(app):
    async with http_client(app) as client:
        response = await client.post(
            f"{PREFIX}/threads", headers=auth_headers(), json={"taskId": 69}
        )
        assert response.status_code == 400
        assert response.json()["code"] == "VALIDATION_FAILED"
