import asyncio
import json

import pytest
from langchain_core.messages import AIMessage
from scripted import PREFIX, ScriptedModel, create_thread, http_client, run, tool_call
from support import HashEmbeddings, auth_headers

from campusbridge_agent.main import create_app
from campusbridge_agent.models.registry import ModelRegistry

MEMORIES = f"{PREFIX}/memories"
SETTINGS = f"{PREFIX}/settings"


def facts(*items):
    return AIMessage(
        content=json.dumps({"memory": [{"text": value} for value in items]}, ensure_ascii=False)
    )


@pytest.fixture
async def memory_agent(settings):
    main = ScriptedModel()
    extractor = ScriptedModel()
    app = create_app(
        settings,
        models=ModelRegistry(
            main_agent=main, memory_extraction=extractor, embedding=HashEmbeddings()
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


async def test_mem0_pgvector_extraction_recall_and_private_input(memory_agent):
    client, model, extractor, memories = memory_agent
    item = "我通常在仙林校区取件"
    extractor.enqueue(facts(item, "学号 123456789"))
    thread = await create_thread(client)
    await run(client, thread, "取件码 898989，" + item)
    await asyncio.gather(*memories._tasks)
    assert "898989" not in str(extractor.calls)
    assert item in str(extractor.calls)
    assert "学号" not in str(await memories.client.get_all(filters={"user_id": "101"}))
    other = await create_thread(client)
    model.enqueue(tool_call("search_memories", {"query": item}))
    _, events = await run(client, other, item)
    assert events[-1]["outcome"]["type"] == "success"
    assert item in str(model.calls[-2][-2].content)
    assert any(item in e.get("content", "") for e in events if e["type"] == "TOOL_CALL_RESULT")
    assert "取件码" not in str(model.calls[-1])


async def test_owner_can_correct_and_remove_memory_without_replaying_deleted_text(memory_agent):
    client, _, extractor, memories = memory_agent
    alice, bob = auth_headers(901), auth_headers(902)
    first = "我喜欢上午送件"
    second = "我喜欢夜间送件"
    extractor.enqueue(facts(first), facts("我习惯到北门取件"))
    await memories.extract(901, first)
    rows = (await client.get(MEMORIES, headers=alice)).json()["data"]["items"]
    assert [m["content"] for m in rows] == [first]
    key = rows[0]["memoryId"]
    path = f"{MEMORIES}/{key}"
    assert (await client.get(MEMORIES, headers=bob)).json()["data"]["items"] == []
    assert (await client.delete(path, headers=bob)).status_code == 404
    assert (await client.patch(path, json={"content": second}, headers=bob)).status_code == 404
    for value in [" ", "用户邮箱 example@test.invalid", "凭证内容", "取件码 321"]:
        assert (await client.patch(path, json={"content": value}, headers=alice)).status_code == 400
    updated = await client.patch(path, json={"content": second}, headers=alice)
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
