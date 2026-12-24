from unittest.mock import AsyncMock
from uuid import uuid4

import pytest
from langgraph.checkpoint.base import empty_checkpoint
from scripted import PREFIX, create_thread, http_client
from sqlalchemy import insert, select
from sqlalchemy.exc import IntegrityError
from support import access_token, auth_headers

from campusbridge_agent.clients.generated.models.task_detail_view_my_role import (
    TaskDetailViewMyRole,
)
from campusbridge_agent.memory.schema import threads, write_executions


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


async def test_framework_checkpoint_and_vector_store_roundtrip(app):
    database = app.state.services.database
    config = {"configurable": {"thread_id": f"th_{uuid4().hex}", "checkpoint_ns": ""}}
    checkpoint = empty_checkpoint()
    checkpoint["channel_values"] = {
        "active_draft_id": 42,
        "active_task_context": {"task_id": 69, "role_in_task": TaskDetailViewMyRole.PROVIDER},
    }
    checkpoint["channel_versions"] = {"active_draft_id": "1", "active_task_context": "1"}
    new_config = await database.checkpointer.aput(
        config, checkpoint, {}, checkpoint["channel_versions"]
    )
    actual = await database.checkpointer.aget(new_config)
    assert actual["channel_values"] == checkpoint["channel_values"]
    assert (
        actual["channel_values"]["active_task_context"]["role_in_task"]
        is TaskDetailViewMyRole.PROVIDER
    )

    namespace = ("users", uuid4().hex, "memories")
    content = "偏好在图书馆附近接单"
    await database.store.aput(namespace, "memory", {"content": content})
    assert (await database.store.aget(namespace, "memory")).value == {"content": content}
    matches = await database.store.asearch(namespace, query=content, limit=5)
    assert matches[0].score == pytest.approx(1.0)
    assert not await database.store.asearch(("users", "other", "memories"), query=content)


async def test_approval_id_is_unique_for_owner_and_thread(app):
    engine = app.state.services.database.engine
    thread_id = f"th_{uuid4().hex}"
    row = {
        "user_id": 101,
        "thread_id": thread_id,
        "approval_id": "test-approval",
        "action_name": "publish_task",
        "param_digest": "a" * 64,
    }
    async with engine.begin() as connection:
        await connection.execute(insert(threads).values(user_id=101, thread_id=thread_id))
        await connection.execute(
            insert(write_executions).values(**row, execution_key="one-" + thread_id)
        )
    with pytest.raises(IntegrityError):
        async with engine.begin() as connection:
            await connection.execute(
                insert(write_executions).values(**row, execution_key="two-" + thread_id)
            )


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


async def test_initial_checkpoint_failure_does_not_publish_a_thread(app, monkeypatch):
    services = app.state.services
    title = f"test-{uuid4().hex}"
    failure = AsyncMock(side_effect=RuntimeError("checkpoint unavailable"))
    monkeypatch.setattr(services.graph, "aupdate_state", failure)
    async with http_client(app) as client:
        response = await client.post(
            f"{PREFIX}/threads", headers=auth_headers(), json={"title": title, "taskId": 69}
        )
    assert response.status_code == 500
    failure.assert_awaited_once()
    async with services.database.engine.connect() as connection:
        directory_entry = await connection.scalar(
            select(threads.c.thread_id).where(threads.c.title == title)
        )
    assert directory_entry is None
