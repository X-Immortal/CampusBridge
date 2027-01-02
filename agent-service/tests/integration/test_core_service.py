"""Exercise the agent against an isolated build of the business service."""

import json
import os
import subprocess
from base64 import b64decode
from datetime import datetime, timedelta
from pathlib import Path
from secrets import token_hex
from zoneinfo import ZoneInfo

import httpx
import pytest
from langchain_core.messages import ToolMessage
from pydantic import AnyHttpUrl
from scripted import (
    PREFIX,
    ScriptedModel,
    approval,
    create_thread,
    finished,
    http_client,
    run,
    task_fields,
    tool_call,
)
from support import JWT_SECRET, PNG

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


async def login(core: httpx.AsyncClient, account: str) -> dict[str, str]:
    response = await core.post(
        "/auth/token/login",
        json={"email": f"{account}@campusbridge.test", "password": "password"},
    )
    response.raise_for_status()
    return {"Authorization": "Bearer " + response.json()["data"]["accessToken"]}


def free_task_fields():
    fields = task_fields()
    fields["rewardType"] = "FREE"
    del fields["rewardAmount"]
    return fields


def native_task_fields():
    fields = {
        **free_task_fields(),
        "title": "代取资料" + token_hex(4),
        "deliveryLocation": "图书馆",
    }
    # Native requests use the business service's local wall time.
    now = datetime.now(ZoneInfo("Asia/Shanghai")).replace(microsecond=0, tzinfo=None)
    fields.update(
        deadline=(now + timedelta(days=1)).isoformat(),
        deliveryDeadline=(now + timedelta(days=2)).isoformat(),
    )
    return fields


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
        headers = await login(core, "chenyue")
        core.headers.update(headers)
        yield agent, model, core, headers


def result(events):
    assert events[-1]["type"] == "RUN_FINISHED" and finished(events), events
    (data,) = [json.loads(e["content"]) for e in events if e["type"] == "TOOL_CALL_RESULT"]
    return data


async def test_my_profile_and_verification_error_match_the_signed_in_account(services):
    client, model, core, _ = services
    headers = await login(core, "caixi")
    thread = await create_thread(client, headers)
    model.enqueue(tool_call("get_my_profile", {}, "profile"))
    _, events = await run(client, thread, "我的个人资料是什么？", headers=headers)
    profile = (await core.get("/users/me/profile", headers=headers)).json()["data"]
    profile["uri"] = f"cb://user/{profile['userId']}"
    if profile["avatarUrl"]:
        profile["avatarUri"] = profile["uri"] + "/avatar"
    assert result(events) == profile
    assert profile["verified"] is False

    model.enqueue(tool_call("create_task_draft", {"title": "校园取件"}, "draft"))
    _, events = await run(client, thread, "帮我存成草稿", headers=headers)
    error = result(events)
    assert error["code"] == "VERIFICATION_REQUIRED"
    assert error["message"] == "请先完成校园实名"


async def test_notification_reference_uses_the_callers_account(services):
    client, model, core, headers = services
    page = await core.get("/notifications", params={"types": "POST_REPLY", "size": 1})
    (notice,) = page.json()["data"]["items"]
    args = {"notificationId": notice["id"]}
    text = f"查看[这条通知](cb://notification/{notice['id']})"

    async def read_notification(account):
        thread = await create_thread(client, account)
        model.enqueue(tool_call("get_notification", args))
        _, events = await run(client, thread, text, headers=account)
        return result(events)

    visible = await read_notification(headers)
    assert visible["uri"] == f"cb://notification/{notice['id']}"
    assert visible["id"] == notice["id"]
    assert visible["content"] == notice["content"]
    assert visible["reply"]["id"] == notice["reply"]["id"]
    denied = await read_notification(await login(core, "caixi"))
    assert denied["code"] == "NOTIFICATION_NOT_FOUND"


async def test_locate_nested_reply_and_read_its_page_against_core(services):
    client, model, core, headers = services
    thread = await create_thread(client, headers)
    page = await core.get("/notifications", params={"types": "POST_REPLY", "size": 100})
    notice = next(
        item for item in page.json()["data"]["items"] if item["reply"] and item["reply"]["parentId"]
    )
    args = {"postId": notice["relatedId"], "replyId": notice["reply"]["id"]}
    uri = f"cb://reply/{args['postId']}/{args['replyId']}"
    model.enqueue(tool_call("locate_post_reply", args, "locate"))
    _, events = await run(
        client,
        thread,
        f"[这条评论]({uri})在哪一楼？",
        headers=headers,
    )
    location = result(events)
    assert location["rootId"] == notice["reply"]["rootId"]
    assert location["rootOffset"] >= 0
    page = {
        "postId": notice["relatedId"],
        "rootReplyId": location["rootId"],
        "page": location["childOffset"] + 1,
        "size": 1,
    }
    model.enqueue(tool_call("list_reply_children", page, "read"))
    _, events = await run(client, thread, "看看这条评论的内容", headers=headers)
    (reply,) = result(events)["items"]
    assert reply["uri"] == uri
    assert reply["id"] == args["replyId"] and reply["content"]


@pytest.mark.parametrize("relation", ["following", "followers"])
async def test_follow_lists_match_the_requested_page(services, relation):
    client, model, core, headers = services
    user_id = (await core.get("/users/me/profile")).json()["data"]["userId"]
    params = {"page": 2, "size": 1}
    native = await core.get(f"/users/{user_id}/{relation}", params=params)
    expected = native.json()["data"]
    model.enqueue(tool_call(f"list_user_{relation}", {"userId": user_id, **params}))
    _, events = await run(
        client,
        await create_thread(client, headers),
        f"查看[同学](cb://user/{user_id})的第二页",
        headers=headers,
    )
    actual = result(events)
    assert actual["page"] == 2 and actual["total"] == expected["total"]
    (person,) = actual["items"]
    assert person["userId"] == expected["items"][0]["userId"]
    assert person["mutualFollow"] == expected["items"][0]["mutualFollow"]


async def test_account_and_fulfillments_match_business_api(services):
    client, model, core, headers = services
    thread = await create_thread(client, headers)
    model.enqueue(tool_call("get_my_points", {}, "account"))
    _, events = await run(client, thread, "我还有多少积分？", headers=headers)
    points = await core.get("/points")
    assert result(events) == points.json()["data"]

    model.enqueue(tool_call("list_my_tasks", {"status": "IN_PROGRESS", "size": 5}, "tasks"))
    _, events = await run(client, thread, "有哪些正在履约的任务？", headers=headers)
    page = await core.get("/users/me/tasks", params={"status": "IN_PROGRESS", "size": 5})
    rows = page.json()["data"]["items"]
    assert rows
    tasks = result(events)
    assert [item["id"] for item in tasks["items"]] == [row["id"] for row in rows]
    model.enqueue(
        tool_call(
            "show_ui",
            {
                "components": [
                    {
                        "id": "root",
                        "component": "List",
                        "children": {"componentId": "title", "path": "/items"},
                    },
                    {"id": "title", "component": "Text", "text": {"path": "title"}},
                ],
                "data_model": tasks,
            },
            "list",
        )
    )
    _, events = await run(client, thread, "把这些任务列出来", headers=headers)
    shown = next(e["content"] for e in events if e.get("activityType") == "a2ui-surface")
    assert shown["a2ui_operations"][-1]["updateDataModel"]["value"] == tasks


@pytest.fixture
async def pending_publish(services):
    client, model, _, headers = services
    thread = await create_thread(client, headers)
    fields = {
        **free_task_fields(),
        "deliveryLocation": "图书馆东门",
        "title": "帮忙取件" + token_hex(4),
    }
    model.enqueue(tool_call("create_task_draft", fields, "draft"))
    _, events = await run(client, thread, "帮我起草取件任务", headers=headers)
    draft = result(events)
    model.enqueue(
        tool_call(
            "publish_task_draft",
            {
                "draftId": draft["id"],
                "draftVersion": draft["draftVersion"],
                **fields,
            },
            "publish",
        )
    )
    _, events = await run(client, thread, "发布这个草稿", headers=headers)
    panel = events[-1]["outcome"]["interrupts"][0]["metadata"]
    assert panel["target"] == {"type": "draft", "draftId": draft["id"], "label": fields["title"]}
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
    path = f"/task-drafts/{draft['id']}"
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
    args = {"title": title}
    model.enqueue(
        tool_call("create_task_draft", args, "first"),
        tool_call("create_task_draft", args, "second"),
    )
    _, events = await run(client, thread, "先存两份一样的草稿", headers=headers)
    assert events[-1]["type"] == "RUN_FINISHED" and finished(events), events
    created = [json.loads(e["content"]) for e in events if e["type"] == "TOOL_CALL_RESULT"]
    assert len(created) == 2
    assert all(item["category"] is None and item["deadline"] is None for item in created)
    ids = {item["id"] for item in created}
    assert len(ids) == 2
    page = await core.get("/task-drafts/page", params={"keyword": title})
    assert {d["id"] for d in page.json()["data"]["items"]} == ids


async def test_direct_publication_and_account_visibility_against_core(services):
    client, model, core, headers = services
    thread = await create_thread(client, headers, confirmImportantActions=False)
    title = "代取图书" + token_hex(4)
    fields = {
        **free_task_fields(),
        "title": title,
        "deliveryLocation": "图书馆东门",
        "routeHint": "寄存柜口令七四",
    }
    model.enqueue(tool_call("publish_task", fields, "direct"))
    _, events = await run(client, thread, "直接发新任务", headers=headers)
    task = result(events)
    assert task["status"] == "OPEN", task
    assert (await core.get("/task-drafts/page", params={"keyword": title})).json()["data"][
        "total"
    ] == 0
    task_id = task["id"]
    model.enqueue(tool_call("get_task_detail", {"taskId": task_id}, "owner"))
    _, owner = await run(client, thread, "我写的私密交付提示是什么？", headers=headers)
    assert result(owner)["routeHint"] == fields["routeHint"]
    other = await login(core, "liangfan")
    other_thread = await create_thread(client, other)
    model.enqueue(tool_call("get_task_detail", {"taskId": task_id}, "visitor"))
    _, visitor = await run(client, other_thread, "查看任务", headers=other)
    visible = result(visitor)
    assert visible["id"] == task_id and visible["routeHint"] is None
    assert "submissions" not in visible and "history" not in visible
    assert fields["routeHint"] not in str(visitor)
    assert (await client.get(f"{PREFIX}/threads/{thread}", headers=other)).status_code == 404
    model.enqueue(
        tool_call(
            "accept_task_directly",
            {"taskId": task_id, "termsVersion": task["termsVersion"]},
            "accept",
        )
    )
    _, panel = await run(client, other_thread, "接下这单", headers=other)
    _, accepted = await run(client, other_thread, resume=approval(panel), headers=other)
    assert result(accepted)["status"] == "IN_PROGRESS"
    model.enqueue(tool_call("get_task_detail", {"taskId": task_id}, "provider"))
    _, provider = await run(client, other_thread, "寄存柜的口令是什么？", headers=other)
    assert result(provider)["routeHint"] == fields["routeHint"]


async def test_reprice_draft_and_edit_task_using_account_visible_content(services):
    client, model, core, headers = services
    thread = await create_thread(client, headers)
    fields = {
        **native_task_fields(),
        "rewardType": "ONLINE",
        "rewardAmount": 10,
        "location": "北门",
        "routeHint": "寄存柜口令三六",
    }
    response = await core.post("/task-drafts", json=fields)
    assert response.is_success, response.text
    original = response.json()["data"]
    draft_id = original["id"]
    model.enqueue(tool_call("get_task_draft", {"draftId": draft_id}, "read"))
    _, events = await run(client, thread, "看一下刚才那份草稿", headers=headers)
    draft = result(events)
    updated = {key: draft[key] for key in fields}
    updated["rewardAmount"] += 5
    args = {**updated, "draftId": draft_id, "draftVersion": draft["draftVersion"]}
    model.enqueue(tool_call("update_task_draft", args, "update"))
    _, saved = await run(client, thread, "报酬加五元，其余照旧", headers=headers)
    current = result(saved)
    assert current.get("draftVersion") == draft["draftVersion"] + 1, current
    stored = (await core.get(f"/task-drafts/{draft_id}")).json()["data"]
    assert stored["rewardAmount"] == 15
    assert all(stored[key] == original[key] for key in fields if key != "rewardAmount")

    model.enqueue(
        tool_call(
            "publish_task_draft", {**args, "draftVersion": current["draftVersion"]}, "publish"
        )
    )
    before = (await core.get("/points")).json()["data"]
    _, waiting = await run(client, thread, "把这份草稿发出去", headers=headers)
    _, published = await run(client, thread, resume=approval(waiting), headers=headers)
    task = result(published)
    assert task.get("rewardAmount") == 15, task
    after = (await core.get("/points")).json()["data"]
    assert after["balance"] == before["balance"] - 15
    assert after["frozenBalance"] == before["frozenBalance"] + 15
    assert (await core.get(f"/task-drafts/{draft_id}")).status_code == 404
    model.enqueue(tool_call("get_task_detail", {"taskId": task["id"]}, "terms"))
    _, detail = await run(client, thread, "现在的约定呢", headers=headers)
    terms = result(detail)
    assert terms["routeHint"] == fields["routeHint"]
    model.enqueue(
        tool_call(
            "edit_task",
            {
                "taskId": terms["id"],
                "termsVersion": terms["termsVersion"],
                **{k: terms[k] for k in fields},
                "location": "东门",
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


async def test_new_applicant_does_not_change_pending_selection(services):
    client, model, core, owner = services
    thread = await create_thread(client, owner)
    response = await core.post(
        "/tasks", json={**native_task_fields(), "matchingMode": "APPLICATION"}
    )
    assert response.is_success, response.text
    task = response.json()["data"]
    path = f"/tasks/{task['id']}"

    async def apply(account, message):
        response = await core.post(
            path + "/applications",
            headers=await login(core, account),
            json={"termsVersion": task["termsVersion"], "message": message},
        )
        assert response.is_success, response.text
        return response.json()["data"]

    first = await apply("liangfan", "五点到")
    args = {
        "taskId": task["id"],
        "applicationId": first["id"],
        "termsVersion": task["termsVersion"],
    }
    model.enqueue(tool_call("select_task_applicant", args, "select"))
    _, waiting = await run(client, thread, "选说五点到的那位", headers=owner)
    await apply("sunqi", "四点能到")
    _, selected = await run(client, thread, resume=approval(waiting), headers=owner)
    accepted = result(selected)
    assert accepted["id"] == first["id"] and accepted["status"] == "ACCEPTED"
    assert (await core.get(path)).json()["data"]["providerId"] == first["applicantId"]


async def accepted_task(core):
    provider = await login(core, "liangfan")
    response = await core.post("/tasks", json=native_task_fields())
    assert response.is_success, response.text
    task = response.json()["data"]
    path = f"/tasks/{task['id']}"
    accepted = await core.post(
        path + "/accept", headers=provider, json={"termsVersion": task["termsVersion"]}
    )
    accepted.raise_for_status()
    return task["id"], provider


async def test_image_ids_come_from_the_callers_dispute_and_chat_queries(services):
    client, model, core, _ = services
    owner = await login(core, "liangfan")
    thread = await create_thread(client, owner)

    async def query(name, args):
        model.enqueue(tool_call(name, args, name))
        _, events = await run(client, thread, "查看相关记录", headers=owner)
        return result(events)

    tasks = await query("list_my_tasks", {"role": "REQUESTER", "status": "DISPUTED"})
    (disputed,) = tasks["items"]
    task = await query("get_task_detail", {"taskId": disputed["id"]})
    dispute_id = task["dispute"]["id"]
    dispute = await query("get_dispute_detail", {"id": dispute_id})
    evidence = {"id": dispute_id, "fileId": dispute["images"][0]["file"]["id"]}
    uri = f"cb://dispute/{dispute_id}/image/{evidence['fileId']}"
    assert dispute["images"][0]["file"]["uri"] == uri
    assert await query("read_dispute_image", evidence) == {
        "uri": uri,
        "message": "已查看争议举证图片",
        **evidence,
    }

    peer_id = (await core.get("/users/me/profile")).json()["data"]["userId"]
    chats = await query("list_conversations", {"size": 100})
    chat = next(row for row in chats["items"] if row["peerUserId"] == peer_id)
    parts = [
        {"type": "task", "taskId": task["id"]},
        {"type": "image", "index": 0},
        {"type": "text", "text": "第二张是细节"},
        {"type": "image", "index": 1},
    ]
    sent = await core.post(
        f"/conversations/{chat['id']}/messages",
        headers=owner,
        files=[
            ("data", (None, json.dumps({"content": parts}), "application/json")),
            ("files", ("full.png", b64decode(PNG), "image/png")),
            ("files", ("detail.png", b64decode(PNG), "image/png")),
        ],
    )
    assert sent.is_success, sent.text
    posted = sent.json()["data"]
    messages = await query("list_messages", {"conversationId": chat["id"]})
    message = next(msg for msg in messages["items"] if msg["id"] == posted["id"])
    task_ref, full, text, photo = message["content"]
    assert task_ref["taskId"] == task["id"] and text == parts[2]
    assert full["fileId"] != photo["fileId"] == posted["content"][3]["fileId"]
    ids = {"conversationId": chat["id"], "messageId": message["id"], "fileId": photo["fileId"]}
    assert photo["uri"] == f"cb://message/{chat['id']}/{message['id']}/image/{photo['fileId']}"
    assert await query("read_message_image", ids) == {
        "message": "已查看私聊图片",
        "uri": photo["uri"],
        **ids,
    }
    latest = messages["items"][-1]
    assert latest["sequence"] == chat["lastSequence"] + 1
    page = await query(
        "list_messages",
        {"conversationId": chat["id"], "afterSequence": latest["sequence"] - 1},
    )
    assert page["items"] == [latest] and not page["hasMore"]
    for name in ("read_dispute_image", "read_message_image"):
        result_message = next(
            m for m in model.calls[-1] if isinstance(m, ToolMessage) and m.tool_call_id == name
        )
        assert result_message.content_blocks[-1]["type"] == "image"

    other = await login(core, "caixi")
    other_thread = await create_thread(client, other)
    for name, args in [
        ("get_dispute_detail", {"id": dispute_id}),
        ("list_messages", {"conversationId": chat["id"]}),
    ]:
        model.enqueue(tool_call(name, args, name))
        _, events = await run(client, other_thread, "查询详情", headers=other)
        assert "code" in result(events)
        assert (
            next(m for m in reversed(model.calls[-1]) if isinstance(m, ToolMessage)).status
            == "error"
        )


async def test_proof_image_permissions_and_receipt_match_core_service(services):
    client, model, core, owner = services
    task_id, provider = await accepted_task(core)
    path = f"/tasks/{task_id}"
    uploaded = await core.post(
        path + "/completion",
        headers=provider,
        files={
            "data": (None, json.dumps({"description": "北门值班室"}), "application/json"),
            "files": ("delivery.png", b64decode(PNG), "image/png"),
        },
    )
    assert uploaded.is_success, uploaded.text
    thread = await create_thread(client, owner)
    model.enqueue(tool_call("get_task_detail", {"taskId": task_id}, "detail"))
    _, events = await run(client, thread, "查看交付记录", headers=owner)
    (submission,) = result(events)["submissions"]
    (image,) = submission["attachments"]
    ids = {"taskId": task_id, "proofId": submission["proof"]["id"], "fileId": image["id"]}
    model.enqueue(tool_call("read_completion_image", ids, "photo"))
    _, events = await run(client, thread, "照片上是什么？", headers=owner)
    assert submission["proof"]["uri"] == f"cb://proof/{task_id}/{ids['proofId']}"
    assert image["uri"] == f"{submission['proof']['uri']}/image/{image['id']}"
    assert result(events) == {"message": "已查看交付凭证图片", "uri": image["uri"], **ids}
    assert PNG not in str(events)
    photo = next(
        m for m in model.calls[-1] if isinstance(m, ToolMessage) and m.tool_call_id == "photo"
    )
    block = photo.content_blocks[-1]
    assert block["type"] == "image" and block.get("base64") == PNG
    other = await login(core, "caixi")
    thread = await create_thread(client, other)
    model.enqueue(tool_call("read_completion_image", ids, "refused"))
    _, events = await run(client, thread, "查看照片", headers=other)
    forbidden = await core.get(
        f"{path}/completion/{ids['proofId']}/images/{image['id']}", headers=other
    )
    assert forbidden.status_code in (403, 404)
    assert result(events)["code"] == forbidden.json()["code"]
    assert PNG not in str(model.calls[-1])


async def test_replacement_proof_requires_its_own_call(services):
    client, model, core, owner = services
    thread = await create_thread(client, owner)
    task_id, provider = await accepted_task(core)
    path = f"/tasks/{task_id}"

    async def submit(description):
        response = await core.post(
            path + "/completion", headers=provider, json={"description": description}
        )
        assert response.is_success, response.text
        return response.json()["data"]["id"]

    original = await submit("已送到")
    args = {"taskId": task_id, "proofId": original}
    model.enqueue(tool_call("confirm_completion", args, "first"))
    _, waiting = await run(client, thread, "确认这份交付", headers=owner)
    rejected = await core.post(
        path + "/completion/reject", json={"proofId": original, "reason": "放在哪里了？"}
    )
    rejected.raise_for_status()
    new = await submit("放在图书馆东门服务台")
    _, stale = await run(client, thread, resume=approval(waiting), headers=owner)
    assert result(stale)["code"] == "TASK_STATE_CONFLICT"

    model.enqueue(tool_call("get_task_detail", {"taskId": task_id}, "check"))
    _, detail = await run(client, thread, "看下补交的说明", headers=owner)
    current = result(detail)
    assert current["status"] == "PENDING_CONFIRMATION"
    proof = next(s["proof"] for s in current["submissions"] if s["proof"]["id"] == new)
    assert proof["description"] == "放在图书馆东门服务台" and proof["submittedAt"]
    model.enqueue(tool_call("confirm_completion", {**args, "proofId": proof["id"]}, "second"))
    _, panel = await run(client, thread, "按新说明验收", headers=owner)
    _, done = await run(client, thread, resume=approval(panel), headers=owner)
    assert result(done) == {"code": "SUCCESS"}
    assert (await core.get(path)).json()["data"]["status"] == "COMPLETED"
