import asyncio
import json
from contextlib import asynccontextmanager
from unittest.mock import AsyncMock
from uuid import uuid4

import httpx2
import pytest
from core_data import error_response
from langchain_core.messages import AIMessage, ToolMessage
from scripted import (
    PREFIX,
    BusinessStub,
    ScriptedModel,
    answer,
    approval,
    create_thread,
    fill_history,
    finished,
    http_client,
    paused_model,
    question_call,
    run,
    task_fields,
    tool_call,
)
from support import PNG, HashEmbeddings, auth_headers, business_id

from campusbridge_agent.clients.generated.models.error_response_code import ErrorResponseCode
from campusbridge_agent.main import create_app
from campusbridge_agent.memory.long_term import BACKGROUND_QUERY
from campusbridge_agent.models.registry import ModelRegistry

MEMORIES = f"{PREFIX}/memories"
SETTINGS = f"{PREFIX}/settings"
MEMORY_TOOLS = {"add_memory", "update_memory", "delete_memory", "search_memories"}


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
    return uuid4()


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


async def test_account_memory_setting_is_private_and_strict(app, uid):
    async with http_client(app) as client:
        alice, bob = auth_headers(uid), auth_headers(uuid4())
        defaults = {"memoryEnabled": True}
        assert (await client.get(SETTINGS, headers=alice)).json()["data"] == defaults
        for bad in [None, 0, "false", 1]:
            assert (
                await client.patch(SETTINGS, json={"memoryEnabled": bad}, headers=alice)
            ).status_code == 400
        assert (
            await client.patch(SETTINGS, json={"userId": business_id(912)}, headers=alice)
        ).status_code == 400
        assert (
            await client.patch(SETTINGS, json={"confirmImportantActions": False}, headers=alice)
        ).status_code == 400
        await client.patch(SETTINGS, json={"memoryEnabled": False}, headers=alice)
        assert (await client.get(SETTINGS, headers=alice)).json()["data"] == {
            "memoryEnabled": False
        }
        assert (await client.get(SETTINGS, headers=bob)).json()["data"] == defaults


def recalled(call):
    for m in call:
        if m.text.startswith("本账号的长期记忆"):
            return json.loads(m.text.split("\n", 1)[1])
    return []


async def memory_result(client, model, thread, uid, tool, args) -> ToolMessage:
    call_id = uuid4().hex
    model.enqueue(tool_call(tool, args, call_id))
    _, events = await run(client, thread, "管理记忆", headers=auth_headers(uid))
    assert events[-1]["type"] == "RUN_FINISHED", events[-1]
    message = next(
        m for m in model.calls[-1] if isinstance(m, ToolMessage) and m.tool_call_id == call_id
    )
    return message


async def act(client, model, thread, uid, tool, args):
    message = await memory_result(client, model, thread, uid, tool, args)
    assert message.status == "success", message
    return json.loads(message.text)


async def memory_error(client, model, thread, uid, tool, args):
    message = await memory_result(client, model, thread, uid, tool, args)
    assert message.status == "error", message
    return message.text


def observe_batches(sdk):
    completed = asyncio.Event()
    add = sdk.add

    async def write(*args, **kwargs):
        try:
            return await add(*args, **kwargs)
        finally:
            completed.set()

    sdk.add = AsyncMock(side_effect=write)
    return completed


async def test_turn_batches_include_six_recent_turns_and_question_context(
    memory_agent, uid, business_route
):
    client, main, extractor, services = memory_agent
    headers = auth_headers(uid)
    thread = await create_thread(client, headers)
    sdk = services.memories.client
    completed = observe_batches(sdk)
    sdk.search = AsyncMock(wraps=sdk.search)
    business_route.side_effect = BusinessStub().respond
    preference = "我习惯用照片作交付凭证"
    extractor.enqueue(facts(preference), facts())
    main.enqueue(tool_call("get_my_points", {}, "points"), question_call())
    _, pending = await run(client, thread, "看看积分", headers=headers)
    main.enqueue(question_call("when"))
    await run(client, thread, headers=headers, resume=answer(pending, "我平常在仙林"))
    stopped = await client.post(f"{PREFIX}/threads/{thread}/stop", headers=headers)
    assert stopped.json()["data"]["cancelled"]
    _, events = await run(client, thread, headers=headers, forwardedProps={"continue": True})
    assert events[-1]["type"] == "RUN_FINISHED"
    for msg in ("第三食堂", "晚上六点", "这次取件口令是南风"):
        await run(client, thread, msg, headers=headers)
    sdk.add.assert_not_awaited()
    await run(client, thread, preference, headers=headers)
    await asyncio.wait_for(completed.wait(), timeout=15)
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
    completed.clear()
    for index in range(6, 11):
        await run(client, thread, f"追加第{index}轮", headers=headers)
    await asyncio.wait_for(completed.wait(), timeout=15)
    assert sdk.add.await_count == 2
    latest = sdk.add.await_args.args[0]
    assert len(latest) == 12 and preference in latest[0]["content"]
    assert "追加第10轮" in latest[-2]["content"] and "南风" not in str(latest)
    other = await create_thread(client, headers)
    await run(client, other, preference, headers=headers)
    assert [m["content"] for m in recalled(main.calls[-1])] == [preference]


async def test_photo_and_form_turns_limit_the_batch_without_sending_raw_data(settings, uid):
    headers = auth_headers(uid)
    settings.memory_extraction_turns = 7
    async with memory_app(settings) as (client, _, extractor, services):
        sdk = services.memories.client
        completed = observe_batches(sdk)
        extractor.enqueue(facts())
        thread = await create_thread(client, headers)
        await run(client, thread, "第一轮已经超出最近六轮", headers=headers)
        photo = {"type": "image", "source": {"type": "data", "mimeType": "image/png", "value": PNG}}
        action = {"name": "preview", "surfaceId": business_id(80), "sourceComponentId": "editor"}
        await run(client, thread, [photo], headers=headers)
        await run(client, thread, headers=headers, forwardedProps={"userAction": action})
        for text in ["在仙林", "晚上有空", "经常打球", "周末也行"]:
            await run(client, thread, text, headers=headers)
        await asyncio.wait_for(completed.wait(), timeout=15)
        rows = sdk.add.await_args.args[0]
        assert "第一轮" not in str(rows)
        assert PNG not in str(rows) and "sourceComponentId" not in str(rows)
        assert "在仙林" in str(rows) and "周末也行" in str(rows)


async def test_idle_batch_after_parallel_resume_includes_answer(settings, uid):
    headers = auth_headers(uid)
    settings.memory_idle_seconds = 1
    async with memory_app(settings) as (client, model, extractor, services):
        sdk = services.memories.client
        completed = observe_batches(sdk)
        thread = await create_thread(client, headers)
        extractor.enqueue(facts(), facts())
        calls = [question_call("home"), tool_call("get_my_points", {}, "points")]
        model.enqueue(AIMessage(content="", tool_calls=[c.tool_calls[0] for c in calls]))
        _, pending = await run(client, thread, "帮我看看积分", headers=headers)
        await asyncio.wait_for(completed.wait(), timeout=15)
        completed.clear()
        await run(client, thread, headers=headers, resume=answer(pending, "我长期住在仙林"))
        await asyncio.wait_for(completed.wait(), timeout=15)
        assert sdk.add.await_count == 2
        rows = sdk.add.await_args.args[0]
        assert "我长期住在仙林" in rows[1]["content"]
        assert "请补充说明" in rows[1]["content"]
        assert "balance" not in str(rows)


async def test_failed_extraction_waits_for_the_next_batch_and_restart_drops_timers(
    settings, uid, caplog
):
    headers = auth_headers(uid)
    settings.memory_extraction_turns = 2
    async with memory_app(settings) as (client, _, _, services):
        thread = await create_thread(client, headers)
        sdk = services.memories.client
        sdk.add = AsyncMock(side_effect=TimeoutError())
        completed = observe_batches(sdk)
        for turn in ["这周五有空", "上午三节课"]:
            await run(client, thread, turn, headers=headers)
        await asyncio.wait_for(completed.wait(), timeout=15)
        assert "Memory extraction failed" in caplog.text
        await run(client, thread, "下周一有课", headers=headers)
        sdk.add.assert_awaited_once()
    async with memory_app(settings) as (client, _, extractor, services):
        sdk = services.memories.client
        completed = observe_batches(sdk)
        extractor.enqueue(facts())
        await run(client, thread, "周二没课", headers=headers)
        sdk.add.assert_not_awaited()
        await run(client, thread, "周三没课", headers=headers)
        await asyncio.wait_for(completed.wait(), timeout=15)
        sdk.add.assert_awaited_once()
        assert "周三没课" in str(extractor.calls)


async def test_only_consumed_inputs_reach_memory_and_continue_reuses_recall(settings, uid):
    headers = auth_headers(uid)
    model, entered, release = paused_model()
    settings.memory_idle_seconds = 1
    async with (
        memory_app(settings, model=model) as (client, _, extractor, services),
        asyncio.timeout(20),
    ):
        thread = await create_thread(client, headers)
        sdk = services.memories.client
        sdk.search = AsyncMock(wraps=sdk.search)
        completed = observe_batches(sdk)
        extractor.enqueue(facts())
        path = f"{PREFIX}/threads/{thread}"
        task = asyncio.create_task(run(client, thread, "我在仙林", headers=headers, runId="active"))
        try:
            await entered.wait()
            resp = await client.post(
                path + "/steer",
                headers=headers,
                json={"messages": [{"role": "user", "content": "周末有时间", "id": "extra"}]},
            )
            assert resp.is_success, resp.text
            assert (await client.post(path + "/stop", headers=headers)).is_success
            _, events = await task
            assert events[-1]["code"] == "RUN_CANCELLED"
        finally:
            release.set()
        await completed.wait()
        sdk.add.assert_awaited_once()
        (first,) = sdk.add.await_args.args[0]
        assert first["content"].endswith("我在仙林")
        completed.clear()
        extractor.enqueue(facts())
        await run(client, thread, headers=headers, forwardedProps={"continue": True})
        await completed.wait()
        assert any(item["content"].endswith("周末有时间") for item in sdk.add.await_args.args[0])
        sdk.search.assert_awaited_once()


async def test_clear_waits_for_running_extraction_and_discards_pending_work(settings, uid):
    headers = auth_headers(uid)
    settings.memory_extraction_turns = 2
    async with memory_app(settings) as (client, _, extractor, services), asyncio.timeout(15):
        thread = await create_thread(client, headers)
        sdk = services.memories.client
        entered, release = asyncio.Event(), asyncio.Event()
        extract = sdk.add

        async def hold(*args, **kwargs):
            entered.set()
            await release.wait()
            return await extract(*args, **kwargs)

        sdk.add = AsyncMock(side_effect=hold)
        extractor.enqueue(facts("我平时周六有空"))
        await run(client, thread, "我平时周六有空", headers=headers)
        await run(client, thread, "周日下午也行", headers=headers)
        try:
            await entered.wait()
            await run(client, thread, "周三上课", headers=headers)
            clear = asyncio.create_task(client.delete(MEMORIES, headers=headers))
            await asyncio.sleep(0)
            assert not clear.done()
        finally:
            release.set()
        assert (await clear).is_success
        assert not (await sdk.get_all(filters={"user_id": str(uid)}))["results"]
        assert not services.memories._extraction.pending
        sdk.add.assert_awaited_once()


@pytest.mark.parametrize("control", ["clear", "disable"])
async def test_reset_limits_future_batches_and_keeps_existing_context(settings, uid, control):
    headers = auth_headers(uid)
    text = "之前我住在鼓楼"
    async with memory_app(settings) as (client, main, _, services):
        sdk = services.memories.client
        await sdk.add(text, user_id=str(uid), infer=False)
        thread = await create_thread(client, headers)
        await run(client, thread, text, headers=headers)
        (saved,) = recalled(main.calls[-1])
        if control == "clear":
            assert (await client.delete(MEMORIES, headers=headers)).is_success
        else:
            assert (
                await client.patch(SETTINGS, json={"memoryEnabled": False}, headers=headers)
            ).is_success
        assert not services.memories._extraction.pending
        if control == "disable":
            await run(client, thread, "这段关闭记忆", headers=headers)
            assert recalled(main.calls[-1]) == [saved]
            assert (
                await client.patch(SETTINGS, json={"memoryEnabled": True}, headers=headers)
            ).is_success

    settings.memory_extraction_turns = 1
    async with memory_app(settings) as (client, main, extractor, services):
        sdk = services.memories.client
        completed = observe_batches(sdk)
        extractor.enqueue(facts(), facts())
        await run(client, thread, "现在已经搬家", headers=headers)
        assert recalled(main.calls[-1]) == [saved]
        await asyncio.wait_for(completed.wait(), timeout=15)
        rows = sdk.add.await_args.args[0]
        assert "现在已经搬家" in str(rows)
        assert text not in str(rows) and "这段关闭记忆" not in str(rows)
        other = await create_thread(client, headers)
        await run(client, other, "我住在哪里", headers=headers)
        assert bool(recalled(main.calls[-1])) == (control == "disable")


async def test_model_crud_is_account_scoped_and_does_not_reextract(memory_agent, uid):
    client, model, extractor, services = memory_agent
    other = uuid4()
    owned = await create_thread(client, auth_headers(uid))
    unrelated = await create_thread(client, auth_headers(other))
    before, after = "我平时在仙林校区取件", "我平时在鼓楼校区取件"
    sdk = services.memories.client
    sdk.get = AsyncMock(wraps=sdk.get)
    added = await act(client, model, owned, uid, "add_memory", {"content": before})
    sdk.get.assert_not_awaited()
    (entry,) = added["results"]
    assert entry["event"] == "ADD" and entry["memory"] == before
    key = {"memory_id": entry["id"]}
    found = await act(client, model, owned, uid, "search_memories", {"query": before})
    (saved,) = found["memories"]
    assert saved["memory_id"] == entry["id"] and saved["content"] == before
    assert saved["created_at"] and saved["updated_at"]
    assert not extractor.calls
    assert (await act(client, model, unrelated, other, "search_memories", {"query": before})) == {
        "memories": []
    }
    for name, args in [("update_memory", {**key, "content": after}), ("delete_memory", key)]:
        assert "未找到" in await memory_error(client, model, unrelated, other, name, args)
    assert (await services.memories.client.get(saved["memory_id"]))["memory"] == before
    sdk.get.reset_mock()
    changed = await act(client, model, owned, uid, "update_memory", {**key, "content": after})
    assert changed == {"message": "Memory updated successfully!"}
    sdk.get.assert_awaited_once_with(entry["id"])
    assert (await sdk.get(entry["id"]))["memory"] == after
    deleted = await act(client, model, owned, uid, "delete_memory", key)
    assert deleted == {"message": "Memory deleted successfully!"}
    assert not await services.memories.client.get(saved["memory_id"])
    history = (await client.get(f"{PREFIX}/threads/{owned}", headers=auth_headers(uid))).json()[
        "data"
    ]["timeline"]
    calls = [item for item in history if item["kind"] == "tool_call"]
    assert [item["name"] for item in calls] == [
        "add_memory",
        "search_memories",
        "update_memory",
        "delete_memory",
    ]
    assert all(item["arguments"] == {} for item in calls)
    assert [item["content"] for item in history if item["kind"] == "tool_result"] == ["{}"] * 4
    assert "未找到" in await memory_error(client, model, owned, uid, "delete_memory", key)


async def test_background_search_is_independent_of_input_kind_and_active_query(memory_agent, uid):
    client, model, _, services = memory_agent
    sdk = services.memories.client
    sdk.search = AsyncMock(wraps=sdk.search)
    headers = auth_headers(uid)
    photo = {"type": "image", "source": {"type": "data", "mimeType": "image/png", "value": PNG}}
    action = {"name": "preview", "surfaceId": business_id(80), "sourceComponentId": "editor"}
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
    key = {"memory_id": saved["results"][0]["id"]}
    name, args = {
        "search": ("search_memories", {"query": "空闲时间"}),
        "add": ("add_memory", {"content": "平时在鼓楼"}),
        "update": ("update_memory", {**key, "content": "周六有空"}),
        "delete": ("delete_memory", key),
    }[operation]
    setattr(sdk, operation, AsyncMock(side_effect=TimeoutError()))
    result = await memory_error(client, model, thread, uid, name, args)
    assert "超时" in result
    assert ("可能已生效" in result) == (operation != "search")


async def test_failed_first_search_keeps_conversation_available_without_repeated_lookups(
    memory_agent, uid, caplog
):
    client, model, _, services = memory_agent
    sdk = services.memories.client
    sdk.search = AsyncMock(side_effect=TimeoutError())
    headers = auth_headers(uid)
    thread = await create_thread(client, headers)
    for message in ["看看任务", "接着说"]:
        _, events = await run(client, thread, message, headers=headers)
        assert finished(events)
        assert not recalled(model.calls[-1])
    sdk.search.assert_awaited_once()
    assert "Memory lookup failed" in caplog.text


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
        history = (await client.get(f"{PREFIX}/threads/{thread}", headers=headers)).json()["data"]
        assert saved["memory_id"] not in str(history["timeline"])
        await run(client, thread, "第二轮", headers=headers)
        await run(client, thread, "还有哪些任务", headers=headers)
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
        await act(
            client, model, other, uid, "update_memory", {**key, "content": "我平时在鼓楼校区取件"}
        )
        await run(client, thread, "更新后", headers=headers)
        assert recalled(model.calls[-1]) == [saved]
        latest = await act(client, model, thread, uid, "search_memories", {"query": "取件校区"})
        assert latest["memories"][0]["content"] == "我平时在鼓楼校区取件"
        await act(client, model, other, uid, "delete_memory", key)
        await run(client, thread, "删除后", headers=headers)
        assert recalled(model.calls[-1]) == [saved]
        assert sdk.search.await_count == 2


async def test_rolling_summary_includes_recall_and_archives_it_with_original_messages(
    settings, uid
):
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
        await fill_history(services, thread)
        model.calls.clear()
        model.enqueue(AIMessage("旧对话摘要"), AIMessage("整理好了"))
        _, events = await run(client, thread, "再看一次", headers=headers)
        assert events[-1]["type"] == "RUN_FINISHED"
        call = model.calls[-1]
        assert "旧对话摘要" in call[1].text
        assert recalled(model.calls[0]) == [saved]
        assert not recalled(call)
        assert saved["memory_id"] not in str(events)
        state = await services.graph.aget_state({"configurable": {"thread_id": thread}})
        assert recalled(state.values["messages"]) == [saved]
        assert saved["memory_id"] in str(state.values["files"])
        await run(client, thread, "继续", headers=headers)
        assert not recalled(model.calls[-1])
        sdk.search.assert_awaited_once()


@pytest.mark.parametrize("action", ["disable", "clear", "update", "delete"])
async def test_account_changes_while_tool_is_running_keep_the_same_context(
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
    assert recalled(model.calls[-1]) == [saved]
    if action == "disable":
        assert MEMORY_TOOLS.isdisjoint(model.bound_tools)
        assert (uid, thread) not in services.memories._extraction.pending


async def test_partial_sdk_clear_is_not_reported_as_success(memory_agent, uid):
    client, _, _, services = memory_agent
    sdk = services.memories.client
    await sdk.add("周六练琴", user_id=str(uid), infer=False)
    sdk.delete_all = AsyncMock(return_value={"message": "Memories deleted successfully!"})
    response = await client.delete(MEMORIES, headers=auth_headers(uid))
    assert response.status_code == 503 and response.json()["code"] == "SERVICE_UNAVAILABLE"
    sdk.delete_all.assert_awaited_once_with(user_id=str(uid))


async def test_account_switch_filters_tools_and_restarts_extraction_on_shared_graph(settings, uid):
    settings.memory_extraction_turns = 3
    headers = auth_headers(uid)
    other_uid = uuid4()
    other = auth_headers(other_uid)
    async with memory_app(settings) as (client, model, extractor, services), asyncio.timeout(20):
        sdk = services.memories.client
        sdk.search = AsyncMock(wraps=sdk.search)
        completed = observe_batches(sdk)
        extractor.enqueue(facts())
        pending = services.memories._extraction.pending
        first = await create_thread(client, headers)
        await run(client, first, "周五学琴", headers=headers)
        tools = model.bound_tools
        assert MEMORY_TOOLS.issubset(tools) and "ask_user" in tools
        timer = pending[uid, first].timer
        assert (
            await client.patch(SETTINGS, json={"memoryEnabled": False}, headers=headers)
        ).is_success
        assert timer.cancelled() and not pending

        thread = await create_thread(client, headers)
        for n in range(4):
            _, events = await run(client, thread, f"关闭期间第{n}轮", headers=headers)
            assert finished(events)
            assert model.bound_tools == tuple(t for t in tools if t not in MEMORY_TOOLS)
            assert not pending and not recalled(model.calls[-1])
        sdk.search.assert_awaited_once()
        sdk.add.assert_not_awaited()
        second = await create_thread(client, other)
        await run(client, second, "我喜欢游泳", headers=other)
        assert model.bound_tools == tools
        assert sdk.search.await_args is not None
        assert sdk.search.await_args.kwargs["filters"] == {"user_id": str(other_uid)}
        assert set(pending) == {(other_uid, second)}

        assert (
            await client.patch(SETTINGS, json={"memoryEnabled": True}, headers=headers)
        ).is_success
        for n in range(1, 3):
            await run(client, thread, f"新交流第{n}轮", headers=headers)
            assert pending[uid, thread].turns == n
            assert model.bound_tools == tools
            sdk.add.assert_not_awaited()
        await run(client, thread, "周三在仙林", headers=headers)
        await completed.wait()
        sdk.add.assert_awaited_once()
        batch = sdk.add.await_args.args[0]
        assert "关闭期间" not in str(batch) and "新交流第1轮" in str(batch)
        assert set(pending) == {(other_uid, second)}
        assert sdk.search.await_count == 2


async def test_disabled_account_and_clear_all_preserve_history_and_other_users(memory_agent, uid):
    other_uid = uuid4()
    client, model, _, services = memory_agent
    headers = auth_headers(uid)
    text = "平时周三下午有空"
    sdk = services.memories.client
    await sdk.add(text, user_id=str(uid), infer=False)
    await sdk.add(text, user_id=str(other_uid), infer=False)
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
        assert "关闭" in await memory_error(client, model, thread, uid, tool, args)
        assert recalled(model.calls[-1]) == [saved]
    assert (await sdk.get(saved["memory_id"]))["memory"] == text
    assert (await client.delete(MEMORIES, headers=headers)).status_code == 200
    assert not await sdk.get(saved["memory_id"])
    assert (await sdk.get_all(filters={"user_id": str(other_uid)}))["results"]
    assert not (await client.get(SETTINGS, headers=headers)).json()["data"]["memoryEnabled"]
    assert (await client.get(MEMORIES, headers=headers)).status_code == 405
    assert (
        await client.delete(f"{MEMORIES}/{saved['memory_id']}", headers=headers)
    ).status_code == 404
    await client.patch(SETTINGS, json={"memoryEnabled": True}, headers=headers)
    await run(client, thread, text, headers=headers)
    assert recalled(model.calls[-1]) == [saved]
    timeline = (await client.get(f"{PREFIX}/threads/{thread}", headers=headers)).json()["data"][
        "timeline"
    ]
    assert timeline[0]["content"] == text


async def test_stale_balance_memory_cannot_replace_live_balance(memory_agent, business_route, uid):
    client, model, _, services = memory_agent
    stub = BusinessStub()
    stub.balance = 0
    fields = task_fields()
    stub.save(business_id(99), fields)
    stub.routes[("POST", f"/task-drafts/{business_id(99)}/publish")] = error_response(
        409, ErrorResponseCode.INSUFFICIENT_POINTS, "积分不足"
    )
    model.enqueue(
        tool_call("get_my_points", {}, "balance"),
        tool_call(
            "publish_task_draft",
            {"draftId": business_id(99), "draftVersion": 1, **fields},
            "publish",
        ),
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
    assert [call[:2] for call in stub.calls] == [
        ("GET", "/points"),
        ("GET", f"/task-drafts/{business_id(99)}"),
    ]
    _, events = await run(client, thread, resume=approval(start), headers=headers)
    assert finished(events)
    assert any(
        "INSUFFICIENT_POINTS" in e["content"] for e in events if e["type"] == "TOOL_CALL_RESULT"
    )
    assert [path for method, path, *_ in stub.calls if method == "POST"] == [
        f"/task-drafts/{business_id(99)}/publish"
    ]
