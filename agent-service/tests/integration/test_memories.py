import asyncio
import json
from unittest.mock import AsyncMock

import httpx2
import pytest
from langchain_core.messages import AIMessage
from scripted import (
    PREFIX,
    BusinessStub,
    ScriptedModel,
    approval,
    create_thread,
    http_client,
    run,
    success,
    task_fields,
    tool_call,
)
from support import HashEmbeddings, auth_headers

from campusbridge_agent.main import create_app
from campusbridge_agent.models.registry import ModelRegistry

MEMORIES = f"{PREFIX}/memories"
SETTINGS = f"{PREFIX}/settings"


def facts(*items):
    return AIMessage(
        content=json.dumps({"memory": [{"text": value} for value in items]}, ensure_ascii=False)
    )


class CampusEmbeddings(HashEmbeddings):
    def embed_query(self, text):
        if "积分" in text:
            return super().embed_query("积分")
        # Keep two campuses on the same topic when testing in-place corrections.
        return super().embed_query(text.replace("仙林校区", "校区").replace("鼓楼校区", "校区"))


@pytest.fixture
def business_route():
    return AsyncMock()


@pytest.fixture
async def memory_agent(settings, business_route):
    main = ScriptedModel()
    extractor = ScriptedModel()
    app = create_app(
        settings,
        business_transport=httpx2.MockTransport(business_route),
        models=ModelRegistry(
            main_agent=main, memory_extraction=extractor, embedding=CampusEmbeddings()
        ),
    )
    async with app.router.lifespan_context(app), http_client(app) as client:
        yield client, main, extractor, app.state.services.memories


async def test_account_preferences_are_private_strict_and_merge_concurrent_patches(app):
    async with http_client(app) as client:
        alice, bob = auth_headers(911), auth_headers(912)
        defaults = {"confirmImportantActions": True, "memoryEnabled": True}
        assert (await client.get(SETTINGS, headers=alice)).json()["data"] == defaults
        for bad in [None, 0, "false", 1]:
            assert (
                await client.patch(SETTINGS, json={"confirmImportantActions": bad}, headers=alice)
            ).status_code == 400
        assert (
            await client.patch(SETTINGS, json={"userId": 912}, headers=alice)
        ).status_code == 400
        await asyncio.gather(
            *(client.patch(SETTINGS, json={key: False}, headers=alice) for key in defaults)
        )
        assert (await client.get(SETTINGS, headers=alice)).json()["data"] == dict.fromkeys(
            defaults, False
        )
        assert (await client.get(SETTINGS, headers=bob)).json()["data"] == defaults


def recalled(call):
    block = next(m for m in call if m.text.startswith("当轮业务上下文"))
    return json.loads(block.text.split("\n", 1)[1])["memory"].get("memories", [])


async def test_mem0_receives_user_context_and_recalls_delivery_preference(memory_agent):
    client, model, extractor, memories = memory_agent
    headers = auth_headers(931)
    preference = "我习惯用照片作交付凭证"
    message = "这次取件口令是南风，" + preference
    extractor.enqueue(facts(preference), facts(), facts())
    thread = await create_thread(client, headers)
    await run(client, thread, message, headers=headers)
    await asyncio.gather(*memories._tasks)
    assert message in str(extractor.calls)
    assert headers["Authorization"].removeprefix("Bearer ") not in str(extractor.calls)
    rows = (await client.get(MEMORIES, headers=headers)).json()["data"]["items"]
    assert [row["content"] for row in rows] == [preference]

    for account, expected in [(headers, [preference]), (auth_headers(933), [])]:
        other = await create_thread(client, account)
        model.enqueue(tool_call("search_memories", {"query": preference}))
        _, events = await run(client, other, preference, headers=account)
        assert events[-1]["outcome"]["type"] == "success"
        assert recalled(model.calls[-2]) == expected
        (result,) = [json.loads(e["content"]) for e in events if e["type"] == "TOOL_CALL_RESULT"]
        assert result["memories"] == expected


async def test_memory_extraction_receives_the_original_user_message(memory_agent):
    client, _, extractor, memories = memory_agent
    headers = auth_headers(932)
    text = (
        "上次在任务 9876543 用过邮箱 example@test.invalid 和 https://example.test/notes，"
        f"示例是 {headers['Authorization']}"
    )
    extractor.enqueue(facts())
    thread = await create_thread(client, headers)
    await run(client, thread, text, headers=headers)
    await asyncio.gather(*memories._tasks)
    assert text in str(extractor.calls)


async def test_owner_can_correct_and_remove_memory_without_replaying_deleted_text(memory_agent):
    client, _, extractor, memories = memory_agent
    alice, bob = auth_headers(901), auth_headers(902)
    first = "我喜欢上午送件"
    second = "我习惯用 eyJdemo.code.example 作为私密交付提示里的取件码示例"
    extractor.enqueue(facts(first), facts("我习惯到北门取件"))
    await memories.extract(901, first)
    rows = (await client.get(MEMORIES, headers=alice)).json()["data"]["items"]
    assert [m["content"] for m in rows] == [first]
    key = rows[0]["memoryId"]
    path = f"{MEMORIES}/{key}"
    assert (await client.get(MEMORIES, headers=bob)).json()["data"]["items"] == []
    assert (await client.delete(path, headers=bob)).status_code == 404
    assert (await client.patch(path, json={"content": second}, headers=bob)).status_code == 404
    assert (await client.patch(path, json={"content": " "}, headers=alice)).status_code == 400
    updated = await client.patch(path, json={"content": second}, headers=alice)
    assert updated.status_code == 200, updated.text
    assert updated.json()["data"]["content"] == second
    assert (await memories.client.get(key))["memory"] == second
    assert (await client.delete(path, headers=alice)).status_code == 200
    assert (await client.delete(path, headers=alice)).status_code == 404
    assert not (await memories.client.search(second, filters={"user_id": "901"}))["results"]
    await memories.extract(901, "我习惯到北门取件")
    assert first not in str(extractor.calls[-1]) and second not in str(extractor.calls[-1])


async def test_disabling_memory_disables_automatic_and_explicit_retrieval(memory_agent):
    client, model, extractor, memories = memory_agent
    headers = auth_headers()
    text = "我在鼓楼接过单"
    extractor.enqueue(facts(text))
    await memories.extract(101, text)
    await client.patch(SETTINGS, json={"memoryEnabled": False}, headers=headers)
    try:
        thread = await create_thread(client)
        model.enqueue(tool_call("search_memories", {"query": "接单"}))
        await run(client, thread, "推荐一个任务")
        assert len(extractor.calls) == 1
        assert text not in str(model.calls)
        assert not memories._tasks
        assert text in (await client.get(MEMORIES, headers=headers)).text
    finally:
        await client.patch(SETTINGS, json={"memoryEnabled": True}, headers=headers)


@pytest.mark.parametrize("operation", ["update", "delete", "disable"])
async def test_memory_changes_invalidate_recall_before_next_inference(
    memory_agent, operation, business_route
):
    client, model, extractor, memories = memory_agent
    uid = {"update": 701, "delete": 702, "disable": 703}[operation]
    headers = auth_headers(uid)
    before, after = "我平时在仙林校区取件", "我平时在鼓楼校区取件"
    extractor.enqueue(facts(before))
    await memories.extract(uid, before)
    page = await client.get(MEMORIES, headers=headers)
    key = page.json()["data"]["items"][0]["memoryId"]
    path = f"{MEMORIES}/{key}"
    thread = await create_thread(client, headers=headers)
    entered, release = asyncio.Event(), asyncio.Event()

    async def drafts(request):
        entered.set()
        await release.wait()
        return success({"items": [], "page": 1, "size": 5, "total": 0})

    business_route.side_effect = drafts
    model.enqueue(tool_call("list_my_task_drafts", {}))
    async with asyncio.timeout(30):
        running = asyncio.create_task(run(client, thread, before, headers=headers))
        try:
            await entered.wait()
            if operation == "disable":
                result = await client.patch(
                    SETTINGS, json={"memoryEnabled": False}, headers=headers
                )
            elif operation == "delete":
                result = await client.delete(path, headers=headers)
            else:
                result = await client.patch(path, json={"content": after}, headers=headers)
            assert result.status_code == 200
        finally:
            release.set()
        _, events = await running
    assert events[-1]["outcome"]["type"] == "success", events

    assert before in recalled(model.calls[0])
    assert before not in recalled(model.calls[-1])
    if operation == "update":
        assert after in recalled(model.calls[-1])


async def test_stale_balance_memory_cannot_replace_live_balance(memory_agent, business_route):
    client, model, extractor, memories = memory_agent
    stub = BusinessStub()
    stub.balance = 0
    stub.routes["GET", "/users/101/profile"] = {"userId": 101, "verified": True}
    stub.routes["GET", "/verifications"] = {"status": "VERIFIED"}
    fields = task_fields()
    stub.save(99, fields)
    stub.routes[("POST", "/task-drafts/99/publish")] = httpx2.Response(
        409, json={"code": "INSUFFICIENT_POINTS", "message": "积分不足"}
    )
    model.enqueue(
        tool_call("get_my_account_overview", {}, "balance"),
        tool_call(
            "publish_task", {"draft_id": 99, "draft_version": 1, "fields": fields}, "publish"
        ),
    )

    business_route.side_effect = stub.respond
    history = "上次发布时积分余额还有 9800"
    extractor.enqueue(facts(history))
    await memories.extract(101, history)
    thread = await create_thread(client)
    _, start = await run(client, thread, "查一下我的积分余额，再帮我发布草稿")
    assert any(history in message.text for message in model.calls[0])
    overview = next(
        json.loads(e["content"])
        for e in start
        if e["type"] == "TOOL_CALL_RESULT" and e["toolCallId"] == "balance"
    )
    assert overview["balance"] == 0
    assert all(method == "GET" for method, *_ in stub.calls)
    _, events = await run(client, thread, resume=approval(start))
    assert events[-1]["outcome"]["type"] == "success"
    assert any(
        "INSUFFICIENT_POINTS" in e["content"] for e in events if e["type"] == "TOOL_CALL_RESULT"
    )
    assert [path for method, path, *_ in stub.calls if method == "POST"] == [
        "/task-drafts/99/publish"
    ]
