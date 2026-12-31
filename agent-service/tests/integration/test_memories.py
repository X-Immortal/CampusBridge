import asyncio
import json
from contextlib import asynccontextmanager
from datetime import timedelta
from secrets import randbelow
from unittest.mock import AsyncMock
from uuid import uuid4

import httpx2
import pytest
from langchain_core.messages import AIMessage, ToolMessage
from scripted import (
    PREFIX,
    BusinessStub,
    ScriptedModel,
    answer,
    approval,
    create_thread,
    fill_history,
    http_client,
    paused_model,
    question_call,
    run,
    task_fields,
    tool_call,
)
from sqlalchemy import func, select, update
from support import PNG, HashEmbeddings, auth_headers

from campusbridge_agent.main import create_app
from campusbridge_agent.memory.long_term import BACKGROUND_QUERY
from campusbridge_agent.memory.schema import threads
from campusbridge_agent.models.registry import ModelRegistry

MEMORIES = f"{PREFIX}/memories"
SETTINGS = f"{PREFIX}/settings"


def facts(*items):
    return AIMessage(
        content=json.dumps({"memory": [{"text": value} for value in items]}, ensure_ascii=False)
    )


class CampusEmbeddings(HashEmbeddings):
    def embed_query(self, text):
        # One shared background dimension and seven deterministic topic dimensions.
        if text == BACKGROUND_QUERY:
            return [1.0, *([0.0] * 7)]
        topic = text.replace("仙林校区", "校区").replace("鼓楼校区", "校区")
        return [3.0, *super().embed_query(topic)[1:]]


@pytest.fixture
def business_route():
    return AsyncMock()


@pytest.fixture
def uid():
    return 10000 + randbelow(100000000)


@asynccontextmanager
async def memory_app(settings, route=None, model=None, extractor=None):
    main = model or ScriptedModel()
    extractor = extractor or ScriptedModel()
    app = create_app(
        settings,
        business_transport=httpx2.MockTransport(route or BusinessStub().respond),
        models=ModelRegistry(
            main_agent=main, memory_extraction=extractor, embedding=CampusEmbeddings()
        ),
    )
    async with app.router.lifespan_context(app), http_client(app) as client:
        yield client, main, extractor, app.state.services


@pytest.fixture
async def memory_agent(settings, business_route):
    async with memory_app(settings, business_route) as services:
        yield services


async def test_account_preferences_are_private_strict_and_merge_concurrent_patches(app, uid):
    async with http_client(app) as client:
        alice, bob = auth_headers(uid), auth_headers(uid + 1)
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
    for m in call:
        if m.text.startswith("本账号的长期记忆"):
            return json.loads(m.text.split("\n", 1)[1])
    return []


async def act(client, model, thread, uid, tool, args, *, error=False):
    call_id = uuid4().hex
    model.enqueue(tool_call(tool, args, call_id))
    _, events = await run(client, thread, "管理记忆", headers=auth_headers(uid))
    assert events[-1]["type"] == "RUN_FINISHED", events[-1]
    message = next(
        m for m in model.calls[-1] if isinstance(m, ToolMessage) and m.tool_call_id == call_id
    )
    assert message.status == ("error" if error else "success"), message
    return message.text if error else json.loads(message.text)


async def progress(services, thread):
    async with services.database.engine.connect() as conn:
        return (await conn.execute(select(threads).where(threads.c.thread_id == thread))).one()


async def wait_for_extraction(services, thread):
    # Observe committed PostgreSQL progress, including a batch resumed on a new app.
    async with asyncio.timeout(15):
        while (await progress(services, thread)).memory_last_at is not None:  # noqa: ASYNC110
            await asyncio.sleep(0.02)
    row = await progress(services, thread)
    assert row.memory_cursor == row.memory_end and row.memory_turns == 0
    return row.memory_cursor


async def mark_idle(services, thread):
    async with services.database.engine.begin() as conn:
        await conn.execute(
            update(threads)
            .where(threads.c.thread_id == thread)
            .values(memory_last_at=func.now() - timedelta(minutes=31))
        )


async def test_turn_and_idle_batches_process_only_new_dialogue(memory_agent, uid, business_route):
    client, main, extractor, services = memory_agent
    headers = auth_headers(uid)
    thread = await create_thread(client, headers)
    sdk = services.memories.client
    sdk.add = AsyncMock(wraps=sdk.add)
    sdk.search = AsyncMock(wraps=sdk.search)
    business_route.side_effect = BusinessStub().respond
    preference = "我习惯用照片作交付凭证"
    extractor.enqueue(facts(preference), facts())
    main.enqueue(tool_call("get_my_points", {}, "points"), question_call())
    _, pending = await run(client, thread, "看看积分", headers=headers)
    await run(client, thread, headers=headers, resume=answer(pending, "我平常在仙林"))
    await run(client, thread, headers=headers, forwardedProps={"continue": True})
    assert (await progress(services, thread)).memory_turns == 1
    for msg in ("第三食堂", "晚上六点", "这次取件口令是南风"):
        await run(client, thread, msg, headers=headers)
    assert (await progress(services, thread)).memory_turns == 4
    assert not extractor.calls
    await run(client, thread, preference, headers=headers)
    first_end = await wait_for_extraction(services, thread)
    sdk.search.assert_awaited_once()
    assert len(extractor.calls) == 1
    assert preference in str(extractor.calls[0]) and "南风" in str(extractor.calls[0])
    assert headers["Authorization"] not in str(extractor.calls[0])
    sdk.add.assert_awaited_once()
    assert sdk.add.await_args.kwargs == {"user_id": str(uid), "infer": True}
    (batch,) = sdk.add.await_args.args
    assert [m["role"] for m in batch[:3]] == ["user", "user", "assistant"]
    assert "请补充说明" in batch[1]["content"] and "我平常在仙林" in batch[1]["content"]
    assert all(m["content"].startswith("[") and "T" in m["content"] for m in batch)
    assert "balance" not in str(batch) and "用户点击" not in str(batch)
    await run(client, thread, "剩余的一轮", headers=headers)
    await mark_idle(services, thread)
    services.extraction.wakeup.set()
    assert await wait_for_extraction(services, thread) > first_end
    latest = sdk.add.await_args.args[0]
    assert len(latest) == 2 and "剩余的一轮" in latest[0]["content"] and "南风" not in str(latest)
    await services.extraction.process_due()
    assert sdk.add.await_count == 2
    other = await create_thread(client, headers)
    await run(client, other, preference, headers=headers)
    assert [m["content"] for m in recalled(main.calls[-1])] == [preference]


async def test_failing_batch_restarts_at_previous_position(settings, uid):
    headers = auth_headers(uid)
    async with memory_app(settings) as (client, _, _, services):
        thread = await create_thread(client, headers)
        await run(client, thread, "我平时周五有空", headers=headers)
        await mark_idle(services, thread)
        services.memories.client.add = AsyncMock(side_effect=RuntimeError("模型超时"))
        await services.extraction.process_due()
        services.memories.client.add.assert_awaited_once()
        failed = await progress(services, thread)
        assert failed.memory_cursor == 0 and failed.memory_turns == 1
    extractor = ScriptedModel()
    extractor.enqueue(facts())
    async with memory_app(settings, extractor=extractor) as (_, _, _, services):
        assert await wait_for_extraction(services, thread) == failed.memory_end
        assert "我平时周五有空" in str(extractor.calls)
        assert len(extractor.calls) == 1


async def test_stop_and_steer_are_one_idle_batch_and_do_not_trigger_a_second_search(settings, uid):
    headers = auth_headers(uid)
    model, entered, release = paused_model()
    async with (
        memory_app(settings, model=model) as (client, _, extractor, services),
        asyncio.timeout(20),
    ):
        thread = await create_thread(client, headers)
        sdk = services.memories.client
        sdk.search = AsyncMock(wraps=sdk.search)
        sdk.add = AsyncMock(wraps=sdk.add)
        extractor.enqueue(facts())
        path = f"{PREFIX}/threads/{thread}/runs/active"
        task = asyncio.create_task(run(client, thread, "我在仙林", headers=headers, runId="active"))
        try:
            await entered.wait()
            resp = await client.post(
                path + "/steer",
                headers=headers,
                json={"messages": [{"role": "user", "content": "周末有时间", "id": "extra"}]},
            )
            assert resp.is_success, resp.text
            assert (await client.post(path + "/cancel", headers=headers)).is_success
            _, events = await task
            assert events[-1]["code"] == "RUN_CANCELLED"
        finally:
            release.set()
        row = await progress(services, thread)
        assert row.memory_turns == 1 and not row.pending_inputs
        await mark_idle(services, thread)
        await services.extraction.process_due()
        first, second = sdk.add.await_args.args[0]
        assert first["content"].endswith("我在仙林") and second["content"].endswith("周末有时间")
        await run(client, thread, headers=headers, forwardedProps={"continue": True})
        sdk.search.assert_awaited_once()


async def test_new_turn_during_extraction_belongs_to_next_batch(settings, uid):
    headers = auth_headers(uid)
    async with memory_app(settings) as (client, _, extractor, services), asyncio.timeout(15):
        thread = await create_thread(client, headers)
        entered, release = asyncio.Event(), asyncio.Event()
        extract = services.memories.client.add

        async def hold(*args, **kwargs):
            entered.set()
            await release.wait()
            return await extract(*args, **kwargs)

        services.memories.client.add = AsyncMock(side_effect=hold)
        extractor.enqueue(facts(), facts())
        for msg in ["第一轮", "第二轮", "第三轮", "甲"]:
            await run(client, thread, msg, headers=headers)
        await run(client, thread, "乙", headers=headers)
        try:
            await entered.wait()
            await run(client, thread, "丙", headers=headers)
        finally:
            release.set()
        async with services.accounts.memory_lock(uid):
            row = await progress(services, thread)
            assert row.memory_turns == 1 and (row.memory_cursor, row.memory_end) == (10, 12)
        await run(client, thread, "丁", headers=headers)
        await mark_idle(services, thread)
        services.extraction.wakeup.set()
        await wait_for_extraction(services, thread)
        batches = services.memories.client.add.await_args_list
        assert len(batches) == 2
        assert "丙" not in str(batches[0].args) and "丙" in str(batches[1].args)
        assert "乙" not in str(batches[1].args)


@pytest.mark.parametrize("control", ["clear", "disable"])
async def test_reset_discards_older_batches_and_loaded_recall(memory_agent, uid, control):
    client, main, extractor, services = memory_agent
    headers = auth_headers(uid)
    sdk = services.memories.client
    text = "之前我住在鼓楼"
    await sdk.add(text, user_id=str(uid), infer=False)
    thread = await create_thread(client, headers)
    await run(client, thread, text, headers=headers)
    assert recalled(main.calls[-1])
    if control == "clear":
        assert (await client.delete(MEMORIES, headers=headers)).status_code == 200
    else:
        await client.patch(SETTINGS, json={"memoryEnabled": False}, headers=headers)
        await run(client, thread, "这段关闭记忆", headers=headers)
        assert not recalled(main.calls[-1])
        await client.patch(SETTINGS, json={"memoryEnabled": True}, headers=headers)
    assert await wait_for_extraction(services, thread) > 0
    query = "现在已经搬家" if control == "clear" else text
    await run(client, thread, query, headers=headers)
    assert bool(recalled(main.calls[-1])) == (control == "disable")
    extractor.enqueue(facts())
    await mark_idle(services, thread)
    await services.extraction.process_due()
    assert len(extractor.calls) == 1
    assert "这段关闭记忆" not in str(extractor.calls)
    if control == "clear":
        assert text not in str(extractor.calls)


async def test_model_crud_is_account_scoped_and_does_not_reextract(memory_agent, uid):
    client, model, extractor, services = memory_agent
    other = uid + 1
    owned = await create_thread(client, auth_headers(uid))
    unrelated = await create_thread(client, auth_headers(other))
    before, after = "我平时在仙林校区取件", "我平时在鼓楼校区取件"
    saved = await act(client, model, owned, uid, "add_memory", {"content": before})
    assert saved["content"] == before
    assert saved["created_at"] and saved["updated_at"]
    key = {"memory_id": saved["memory_id"]}
    found = await act(client, model, owned, uid, "search_memories", {"query": before})
    assert found == {"memories": [saved]}
    assert not extractor.calls
    assert (await act(client, model, unrelated, other, "search_memories", {"query": before})) == {
        "memories": []
    }
    for name, args in [("update_memory", {**key, "content": after}), ("delete_memory", key)]:
        assert "未找到" in await act(client, model, unrelated, other, name, args, error=True)
    assert (await services.memories.client.get(saved["memory_id"]))["memory"] == before
    changed = await act(client, model, owned, uid, "update_memory", {**key, "content": after})
    assert changed["memory_id"] == saved["memory_id"] and changed["content"] == after
    await act(client, model, owned, uid, "delete_memory", key)
    assert not await services.memories.client.get(saved["memory_id"])
    assert "未找到" in await act(client, model, owned, uid, "delete_memory", key, error=True)


async def test_background_search_is_independent_of_input_kind_and_active_query(memory_agent, uid):
    client, model, _, services = memory_agent
    sdk = services.memories.client
    sdk.search = AsyncMock(wraps=sdk.search)
    headers = auth_headers(uid)
    photo = {"type": "image", "source": {"type": "data", "mimeType": "image/png", "value": PNG}}
    action = {"name": "preview", "surfaceId": "draft", "sourceComponentId": "editor"}
    for message, props in [("你好", {}), ([photo], {}), (None, {"userAction": action})]:
        thread = await create_thread(client, headers)
        sdk.search.reset_mock()
        _, events = await run(client, thread, message, headers=headers, forwardedProps=props)
        assert events[-1]["type"] == "RUN_FINISHED"
        await run(client, thread, "还记得我教过什么吗", headers=headers)
        sdk.search.assert_awaited_once_with(
            BACKGROUND_QUERY, filters={"user_id": str(uid)}, top_k=10
        )
        await act(client, model, thread, uid, "search_memories", {"query": "家教经历"})
        sdk.search.assert_awaited_with("家教经历", filters={"user_id": str(uid)}, top_k=5)
        assert sdk.search.await_count == 2


@pytest.mark.parametrize("operation", ["search", "add", "update", "delete"])
async def test_memory_timeout_returns_a_tool_error_to_the_model(memory_agent, uid, operation):
    client, model, _, services = memory_agent
    sdk = services.memories.client
    thread = await create_thread(client, auth_headers(uid))
    saved = await act(client, model, thread, uid, "add_memory", {"content": "周五有空"})
    key = {"memory_id": saved["memory_id"]}
    name, args = {
        "search": ("search_memories", {"query": "空闲时间"}),
        "add": ("add_memory", {"content": "平时在鼓楼"}),
        "update": ("update_memory", {**key, "content": "周六有空"}),
        "delete": ("delete_memory", key),
    }[operation]
    setattr(sdk, operation, AsyncMock(side_effect=TimeoutError()))
    result = await act(client, model, thread, uid, name, args, error=True)
    assert "超时" in result
    assert ("可能已生效" in result) == (operation != "search")


async def test_checkpoint_reuses_account_recall_across_tool_calls_and_cold_start(settings, uid):
    preference = "我平时在仙林校区取件"
    headers = auth_headers(uid)
    async with memory_app(settings) as (client, model, _, services):
        sdk = services.memories.client
        await sdk.add(preference, user_id=str(uid), infer=False)
        sdk.search = AsyncMock(wraps=sdk.search)
        thread = await create_thread(client, headers)
        model.enqueue(
            tool_call("list_my_task_drafts", {}, "drafts"),
            tool_call("list_my_task_drafts", {}, "again"),
        )
        _, events = await run(client, thread, preference, headers=headers)
        assert events[-1]["type"] == "RUN_FINISHED"
        assert len(model.calls) == 3
        (saved,) = recalled(model.calls[0])
        assert saved["content"] == preference
        assert all(recalled(call) == [saved] for call in model.calls)
        assert saved["memory_id"] not in str(events)
        await run(client, thread, "第二轮", headers=headers)
        await run(client, thread, forwardedProps={"continue": True}, headers=headers)
        sdk.search.assert_awaited_once_with(
            BACKGROUND_QUERY, filters={"user_id": str(uid)}, top_k=10
        )
    async with memory_app(settings) as (client, model, _, services):
        sdk = services.memories.client
        sdk.search = AsyncMock(wraps=sdk.search)
        await run(client, thread, "重启后", headers=headers)
        assert recalled(model.calls[-1]) == [saved]
        sdk.search.assert_not_awaited()
        other = await create_thread(client, headers)
        key = {"memory_id": saved["memory_id"]}
        changed = await act(
            client, model, other, uid, "update_memory", {**key, "content": "我平时在鼓楼校区取件"}
        )
        await run(client, thread, "更新后", headers=headers)
        assert recalled(model.calls[-1]) == [changed]
        await act(client, model, other, uid, "delete_memory", key)
        await run(client, thread, "删除后", headers=headers)
        assert not recalled(model.calls[-1])
        assert sdk.search.await_count == 1


async def test_recall_survives_rolling_summary_outside_the_archived_messages(settings, uid):
    headers = auth_headers(uid)
    model = ScriptedModel(profile={"max_input_tokens": 48000})
    async with memory_app(settings, model=model) as (client, _, _, services):
        sdk = services.memories.client
        preference = "平时习惯在北门取件"
        await sdk.add(preference, user_id=str(uid), infer=False)
        sdk.search = AsyncMock(wraps=sdk.search)
        thread = await create_thread(client, headers)
        await run(client, thread, preference, headers=headers)
        (saved,) = recalled(model.calls[0])
        await fill_history(client._transport.app, thread)
        model.calls.clear()
        model.enqueue(AIMessage("旧对话摘要"), AIMessage("整理好了"))
        _, events = await run(client, thread, "再看一次", headers=headers)
        assert events[-1]["type"] == "RUN_FINISHED"
        call = model.calls[-1]
        assert "旧对话摘要" in call[1].text
        assert recalled(call[2:3]) == [saved]
        assert saved["memory_id"] not in str(events)
        state = await services.graph.aget_state({"configurable": {"thread_id": thread}})
        assert state.values["recall"]["items"] == [saved]
        assert saved["memory_id"] not in str(state.values["files"])
        await run(client, thread, "继续", headers=headers)
        assert recalled(model.calls[-1]) == [saved]
        sdk.search.assert_awaited_once()


@pytest.mark.parametrize("action", ["disable", "clear", "update", "delete"])
async def test_account_changes_while_tool_is_running_apply_at_next_inference(
    memory_agent, business_route, uid, action
):
    client, model, _, services = memory_agent
    headers = auth_headers(uid)
    original = "我平时在仙林校区取件"
    sdk = services.memories.client
    await sdk.add(original, user_id=str(uid), infer=False)
    entered, release = asyncio.Event(), asyncio.Event()

    async def pause(request):
        entered.set()
        await release.wait()
        return await BusinessStub().respond(request)

    business_route.side_effect = pause
    thread = await create_thread(client, headers)
    model.enqueue(tool_call("get_my_points", {}, "points"))
    async with asyncio.timeout(20):
        running = asyncio.create_task(run(client, thread, original, headers=headers))
        try:
            await entered.wait()
            (saved,) = recalled(model.calls[0])
            assert saved["content"] == original
            if action == "disable":
                assert (
                    await client.patch(SETTINGS, headers=headers, json={"memoryEnabled": False})
                ).is_success
            elif action == "clear":
                assert (await client.delete(MEMORIES, headers=headers)).is_success
            else:
                other = await create_thread(client, headers)
                args = {"memory_id": saved["memory_id"]}
                if action == "update":
                    args["content"] = "我平时在鼓楼校区取件"
                await act(client, model, other, uid, f"{action}_memory", args)
        finally:
            release.set()
        _, events = await running
    assert events[-1]["type"] == "RUN_FINISHED"
    points = next(
        m for m in model.calls[-1] if isinstance(m, ToolMessage) and m.tool_call_id == "points"
    )
    assert points.status == "success" and json.loads(points.text)["balance"] == 50
    loaded = recalled(model.calls[-1])
    if action == "update":
        assert [item["content"] for item in loaded] == ["我平时在鼓楼校区取件"]
    else:
        assert loaded == []


async def test_partial_sdk_clear_is_not_reported_as_success(memory_agent, uid):
    client, _, _, services = memory_agent
    sdk = services.memories.client
    await sdk.add("周六练琴", user_id=str(uid), infer=False)
    sdk.delete_all = AsyncMock(return_value={"message": "Memories deleted successfully!"})
    response = await client.delete(MEMORIES, headers=auth_headers(uid))
    assert response.status_code == 503 and response.json()["code"] == "SERVICE_UNAVAILABLE"
    sdk.delete_all.assert_awaited_once_with(user_id=str(uid))


async def test_disabled_account_and_clear_all_preserve_history_and_other_users(memory_agent, uid):
    client, model, _, services = memory_agent
    headers = auth_headers(uid)
    text = "平时周三下午有空"
    sdk = services.memories.client
    await sdk.add(text, user_id=str(uid), infer=False)
    await sdk.add(text, user_id=str(uid + 1), infer=False)
    thread = await create_thread(client, headers)
    await run(client, thread, text, headers=headers)
    (saved,) = recalled(model.calls[0])
    assert (
        await client.patch(SETTINGS, json={"memoryEnabled": False}, headers=headers)
    ).status_code == 200
    key = {"memory_id": saved["memory_id"]}
    for tool, args in [
        ("search_memories", {"query": text}),
        ("add_memory", {"content": text}),
        ("update_memory", {**key, "content": "新偏好"}),
        ("delete_memory", key),
    ]:
        assert "关闭" in await act(client, model, thread, uid, tool, args, error=True)
        assert not recalled(model.calls[-1])
    assert (await sdk.get(saved["memory_id"]))["memory"] == text
    assert (await client.delete(MEMORIES, headers=headers)).status_code == 200
    assert not await sdk.get(saved["memory_id"])
    assert (await sdk.get_all(filters={"user_id": str(uid + 1)}))["results"]
    assert not (await client.get(SETTINGS, headers=headers)).json()["data"]["memoryEnabled"]
    assert (await client.get(MEMORIES, headers=headers)).status_code == 405
    assert (
        await client.delete(f"{MEMORIES}/{saved['memory_id']}", headers=headers)
    ).status_code == 404
    await client.patch(SETTINGS, json={"memoryEnabled": True}, headers=headers)
    await run(client, thread, text, headers=headers)
    assert not recalled(model.calls[-1])
    timeline = (await client.get(f"{PREFIX}/threads/{thread}", headers=headers)).json()["data"][
        "timeline"
    ]
    assert timeline[0]["content"] == text


async def test_stale_balance_memory_cannot_replace_live_balance(memory_agent, business_route, uid):
    client, model, _, services = memory_agent
    stub = BusinessStub()
    stub.balance = 0
    fields = task_fields()
    stub.save(99, fields)
    stub.routes[("POST", "/task-drafts/99/publish")] = httpx2.Response(
        409, json={"code": "INSUFFICIENT_POINTS", "message": "积分不足"}
    )
    model.enqueue(
        tool_call("get_my_points", {}, "balance"),
        tool_call("publish_task_draft", {"draftId": 99, "draftVersion": 1, **fields}, "publish"),
    )

    business_route.side_effect = stub.respond
    history = "上次发布时积分余额还有 9800"
    headers = auth_headers(uid)
    await services.memories.client.add(history, user_id=str(uid), infer=False)
    thread = await create_thread(client, headers)
    _, start = await run(client, thread, "查一下我的积分余额，再帮我发布草稿", headers=headers)
    assert any(history in message.text for message in model.calls[0])
    points = next(
        json.loads(e["content"])
        for e in start
        if e["type"] == "TOOL_CALL_RESULT" and e["toolCallId"] == "balance"
    )
    assert points["balance"] == 0
    assert [call[:2] for call in stub.calls] == [("GET", "/points")]
    _, events = await run(client, thread, resume=approval(start), headers=headers)
    assert events[-1]["outcome"]["type"] == "success"
    assert any(
        "INSUFFICIENT_POINTS" in e["content"] for e in events if e["type"] == "TOOL_CALL_RESULT"
    )
    assert [path for method, path, *_ in stub.calls if method == "POST"] == [
        "/task-drafts/99/publish"
    ]
