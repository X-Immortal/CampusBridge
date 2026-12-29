"""Exercise the agent against an isolated build of the business service."""

import json
import os
import subprocess
from datetime import datetime, timedelta
from pathlib import Path
from secrets import token_hex
from zoneinfo import ZoneInfo

import httpx
import pytest
from pydantic import AnyHttpUrl
from scripted import (
    PREFIX,
    ScriptedModel,
    approval,
    create_thread,
    http_client,
    run,
    task_fields,
    tool_call,
)
from support import JWT_SECRET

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
    model = ScriptedModel()
    app = create_app(settings, models=ModelRegistry(main_agent=model))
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
    model.enqueue(
        tool_call(
            "publish_task",
            {
                "draft_id": draft["draftId"],
                "draft_version": draft["draftVersion"],
                "fields": fields,
            },
            "publish",
        )
    )
    _, events = await run(client, thread, "发布这个草稿", headers=headers)
    return thread, draft, fields, approval(events)


async def test_approval_authorizes_only_its_pending_call(services, pending_publish):
    client, _, core, headers = services
    thread, _, fields, consent = pending_publish
    params = {"role": "REQUESTER", "keyword": fields["title"]}
    before = await core.get("/users/me/tasks", params=params)
    assert before.json()["data"]["total"] == 0
    _, events = await run(client, thread, resume=consent, headers=headers)
    task = result(events)
    duplicate, _ = await run(client, thread, resume=consent, headers=headers)
    assert duplicate.status_code == 409
    detail = (await client.get(f"{PREFIX}/threads/{thread}", headers=headers)).json()["data"]
    assert [item["kind"] for item in detail["timeline"] if item.get("toolCallId") == "publish"] == [
        "tool_call",
        "decision",
        "tool_result",
    ]
    after = await core.get("/users/me/tasks", params=params)
    (published,) = after.json()["data"]["items"]
    assert published["id"] == task["id"]
    assert published["title"] == fields["title"]


async def test_core_rejects_an_outdated_draft_version_after_confirmation(services, pending_publish):
    client, _, core, headers = services
    thread, draft, fields, consent = pending_publish
    path = f"/task-drafts/{draft['draftId']}"
    stored = (await core.get(path)).json()["data"]
    edited = {key: stored[key] for key in fields}
    edited["title"] += "（已修改）"
    edit = await core.put(path, params={"draftVersion": draft["draftVersion"]}, json=edited)
    edit.raise_for_status()
    response, events = await run(client, thread, resume=consent, headers=headers)
    assert response.status_code == 200
    assert result(events)["code"] == "RESOURCE_CONFLICT"
    saved = await core.get(path)
    assert saved.json()["data"]["title"] == edited["title"]
    tasks = await core.get(
        "/users/me/tasks", params={"role": "REQUESTER", "keyword": fields["title"]}
    )
    assert tasks.json()["data"]["total"] == 0


async def test_two_identical_calls_create_distinct_drafts_against_core(services):
    client, model, core, headers = services
    thread = await create_thread(client, headers)
    title = "代取图书" + token_hex(4)
    args = {"fields": {"title": title}}
    model.enqueue(
        tool_call("save_task_draft", args, "first"), tool_call("save_task_draft", args, "second")
    )
    _, events = await run(client, thread, "先存两份一样的草稿", headers=headers)
    assert events[-1]["outcome"]["type"] == "success", events
    created = [json.loads(e["content"]) for e in events if e["type"] == "TOOL_CALL_RESULT"]
    assert len(created) == 2
    ids = {item["draftId"] for item in created}
    assert len(ids) == 2
    page = await core.get("/task-drafts/page", params={"keyword": title})
    assert {d["id"] for d in page.json()["data"]["items"]} == ids


async def test_direct_publication_and_account_visibility_against_core(services):
    client, model, core, headers = services
    thread = await create_thread(client, headers)
    title = "代取图书" + token_hex(4)
    fields = {
        **task_fields(),
        "title": title,
        "deliveryLocation": "图书馆东门",
        "routeHint": "寄存柜口令七四",
    }
    settings = f"{PREFIX}/settings"
    change = await client.patch(settings, headers=headers, json={"confirmImportantActions": False})
    assert change.json()["data"]["confirmImportantActions"] is False
    try:
        model.enqueue(tool_call("publish_task", {"fields": fields}, "direct"))
        _, events = await run(client, thread, "直接发新任务", headers=headers)
        task = result(events)
        assert task["status"] == "OPEN", task
        assert (await core.get("/task-drafts/page", params={"keyword": title})).json()["data"][
            "total"
        ] == 0
        task_id = task["id"]
        model.enqueue(tool_call("get_task_detail", {"task_id": task_id}, "owner"))
        _, owner = await run(client, thread, "我写的私密交付提示是什么？", headers=headers)
        assert result(owner)["routeHint"] == fields["routeHint"]
        login = await core.post(
            "/auth/token/login",
            json={"email": "liangfan@campusbridge.test", "password": "password"},
        )
        other = {"Authorization": "Bearer " + login.json()["data"]["accessToken"]}
        other_thread = await create_thread(client, other)
        model.enqueue(tool_call("get_task_detail", {"task_id": task_id}, "visitor"))
        _, visitor = await run(client, other_thread, "查看任务", headers=other)
        assert result(visitor)["id"] == task_id
        assert fields["routeHint"] not in str(visitor)
        assert (await client.get(f"{PREFIX}/threads/{thread}", headers=other)).status_code == 404
        model.enqueue(
            tool_call(
                "accept_task_directly",
                {"task_id": task_id, "terms_version": task["termsVersion"]},
                "accept",
            )
        )
        _, panel = await run(client, other_thread, "接下这单", headers=other)
        _, accepted = await run(client, other_thread, resume=approval(panel), headers=other)
        assert result(accepted)["status"] == "IN_PROGRESS"
        model.enqueue(tool_call("get_task_detail", {"task_id": task_id}, "provider"))
        _, provider = await run(client, other_thread, "寄存柜的口令是什么？", headers=other)
        assert result(provider)["routeHint"] == fields["routeHint"]
    finally:
        await client.patch(settings, headers=headers, json={"confirmImportantActions": True})


async def test_reprice_draft_and_edit_task_using_account_visible_content(services):
    client, model, core, headers = services
    thread = await create_thread(client, headers)
    fields = {
        **task_fields(),
        "title": "代取资料" + token_hex(4),
        "location": "北门",
        "deliveryLocation": "图书馆",
        "routeHint": "寄存柜口令三六",
    }
    # Native requests use the business service's local wall time.
    now = datetime.now(ZoneInfo("Asia/Shanghai")).replace(microsecond=0, tzinfo=None)
    fields.update(
        deadline=(now + timedelta(days=1)).isoformat(),
        deliveryDeadline=(now + timedelta(days=2)).isoformat(),
    )
    response = await core.post("/task-drafts", json=fields)
    assert response.is_success, response.text
    original = response.json()["data"]
    draft_id = original["id"]
    model.enqueue(tool_call("get_task_draft", {"draft_id": draft_id}, "read"))
    _, events = await run(client, thread, "看一下刚才那份草稿", headers=headers)
    draft = result(events)
    updated = {key: draft[key] for key in fields}
    updated["rewardAmount"] += 5
    args = {"fields": updated, "draft_id": draft_id, "draft_version": draft["draftVersion"]}
    model.enqueue(tool_call("save_task_draft", args, "update"))
    _, saved = await run(client, thread, "报酬加五元，其余照旧", headers=headers)
    current = result(saved)
    assert current.get("draftVersion") == draft["draftVersion"] + 1, current
    stored = (await core.get(f"/task-drafts/{draft_id}")).json()["data"]
    assert stored["rewardAmount"] == 15
    assert all(stored[key] == original[key] for key in fields if key != "rewardAmount")

    model.enqueue(
        tool_call("publish_task", {**args, "draft_version": current["draftVersion"]}, "publish")
    )
    _, waiting = await run(client, thread, "把这份草稿发出去", headers=headers)
    _, published = await run(client, thread, resume=approval(waiting), headers=headers)
    task = result(published)
    assert task["rewardAmount"] == 15
    assert (await core.get(f"/task-drafts/{draft_id}")).status_code == 404
    model.enqueue(tool_call("get_task_detail", {"task_id": task["id"]}, "terms"))
    _, detail = await run(client, thread, "现在的约定呢", headers=headers)
    terms = result(detail)
    assert terms["routeHint"] == fields["routeHint"]
    model.enqueue(
        tool_call(
            "edit_task",
            {
                "task_id": terms["id"],
                "terms_version": terms["termsVersion"],
                "fields": {**{k: terms[k] for k in fields}, "location": "东门"},
            },
            "edit",
        )
    )
    _, panel = await run(client, thread, "把取件地点改到东门", headers=headers)
    _, edited = await run(client, thread, resume=approval(panel), headers=headers)
    assert result(edited)["termsVersion"] > terms["termsVersion"]
    final = (await core.get(f"/tasks/{task['id']}")).json()["data"]
    assert final["location"] == "东门"
    assert all(final[k] == stored[k] for k in fields if k != "location")
