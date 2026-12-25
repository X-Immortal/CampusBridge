"""Exercise the agent against an isolated build of the business service."""

import json
import os
import subprocess
from pathlib import Path
from secrets import token_hex

import httpx
import pytest
from pydantic import AnyHttpUrl
from scripted import (
    ScriptedModel,
    approval,
    create_thread,
    http_client,
    run,
    task_fields,
    tool_call,
)
from support import JWT_SECRET, HashEmbeddings

from campusbridge_agent.main import create_app
from campusbridge_agent.models.registry import ModelRegistry

HERE = Path(__file__).resolve().parent


@pytest.fixture(scope="module")
def core_url():
    project = f"campusbridge-agent-{token_hex(8)}"
    env = {
        **os.environ,
        "MYSQL_ROOT_PASSWORD": token_hex(24),
        "MYSQL_PASSWORD": token_hex(24),
        "AGENT_POSTGRES_PASSWORD": token_hex(24),
        "JWT_SECRET": JWT_SECRET,
        "CAMPUSBRIDGE_IDENTITY_SECRET": "",
        "CAMPUSBRIDGE_MAIL_CHANNEL": "log",
    }

    def compose(*args: str) -> str:
        return subprocess.check_output(
            [
                "docker",
                "compose",
                "--env-file",
                os.devnull,
                "-p",
                project,
                "-f",
                HERE.parents[2] / "deploy/test/docker-compose.yml",
                "-f",
                HERE / "core-service.compose.yml",
                *args,
            ],
            env=env,
            text=True,
        ).strip()

    try:
        compose("up", "--build", "--wait", "--wait-timeout", "120", "core-service")
        yield "http://" + compose("port", "core-service", "8080")
    finally:
        compose("down", "--volumes", "--rmi", "local")


@pytest.fixture
async def services(core_url, settings, monkeypatch):
    monkeypatch.setenv("NO_PROXY", "127.0.0.1")
    settings.business_api_base_url = AnyHttpUrl(core_url)
    settings.langfuse_public_key = settings.langfuse_secret_key = None
    model = ScriptedModel()
    app = create_app(settings, models=ModelRegistry(main_agent=model, embedding=HashEmbeddings()))
    async with (
        httpx.AsyncClient(base_url=core_url + "/api/v1", trust_env=False) as core,
        app.router.lifespan_context(app),
        http_client(app) as agent,
    ):
        login = await core.post(
            "/auth/token/login", json={"email": "chenyue@campusbridge.test", "password": "password"}
        )
        login.raise_for_status()
        headers = {"Authorization": "Bearer " + login.json()["data"]["accessToken"]}
        core.headers.update(headers)
        yield agent, model, core, headers


def result(events):
    assert events[-1]["outcome"]["type"] == "success", events
    (data,) = [json.loads(e["content"]) for e in events if e["type"] == "TOOL_CALL_RESULT"]
    return data


async def test_account_and_fulfillments_match_business_api(services):
    client, model, core, headers = services
    thread = await create_thread(client, headers)
    model.enqueue(tool_call("get_my_account_overview", {}, "account"))
    _, events = await run(client, thread, "我还有多少积分？", headers=headers)
    points = await core.get("/points")
    assert result(events)["balance"] == points.json()["data"]["balance"]

    model.enqueue(tool_call("list_my_fulfillments", {}, "tasks"))
    _, events = await run(client, thread, "有哪些正在履约的任务？", headers=headers)
    page = await core.get("/users/me/tasks", params={"status": "IN_PROGRESS", "size": 5})
    rows = page.json()["data"]["items"]
    assert rows
    assert [item["id"] for item in result(events)["items"]] == [row["id"] for row in rows]


@pytest.fixture
async def pending_publish(services):
    client, model, _, headers = services
    thread = await create_thread(client, headers)
    fields = {**task_fields(), "deliveryLocation": "图书馆东门", "title": "帮忙取件" + token_hex(4)}
    model.enqueue(tool_call("save_task_draft", {"fields": fields}, "draft"))
    _, events = await run(client, thread, "帮我起草取件任务", headers=headers)
    draft = result(events)
    model.enqueue(tool_call("publish_task", {"draft_id": draft["draftId"]}, "publish"))
    _, events = await run(client, thread, "发布这个草稿", headers=headers)
    return thread, draft, fields, approval(events)


async def test_approval_publishes_once_and_replays_the_same_task(services, pending_publish):
    client, _, core, headers = services
    thread, _, fields, consent = pending_publish
    params = {"role": "REQUESTER", "keyword": fields["title"]}
    before = await core.get("/users/me/tasks", params=params)
    assert before.json()["data"]["total"] == 0
    _, events = await run(client, thread, resume=consent, headers=headers)
    task = result(events)
    _, replay = await run(client, thread, resume=consent, headers=headers)
    assert replay[-1]["result"]["id"] == task["id"]
    after = await core.get("/users/me/tasks", params=params)
    (published,) = after.json()["data"]["items"]
    assert published["id"] == task["id"]
    assert published["title"] == fields["title"]


async def test_native_draft_edit_invalidates_pending_approval(services, pending_publish):
    client, _, core, headers = services
    thread, draft, fields, consent = pending_publish
    path = f"/task-drafts/{draft['draftId']}"
    stored = (await core.get(path)).json()["data"]
    edited = {key: stored[key] for key in fields}
    edited["title"] += "（已修改）"
    edit = await core.put(path, params={"draftVersion": draft["draftVersion"]}, json=edited)
    edit.raise_for_status()
    response, _ = await run(client, thread, resume=consent, headers=headers)
    assert response.status_code == 409
    assert response.json()["code"] == "APPROVAL_STALE"
    saved = await core.get(path)
    assert saved.json()["data"]["title"] == edited["title"]
    tasks = await core.get(
        "/users/me/tasks", params={"role": "REQUESTER", "keyword": fields["title"]}
    )
    assert tasks.json()["data"]["total"] == 0
