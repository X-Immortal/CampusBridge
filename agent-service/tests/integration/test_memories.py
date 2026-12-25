import asyncio
from uuid import uuid4

from langchain_core.messages import AIMessage
from scripted import PREFIX, ScriptedModel, http_client, tool_call
from support import HashEmbeddings, auth_headers

from campusbridge_agent.clients.generated.models.user_view_role import UserViewRole
from campusbridge_agent.main import create_app
from campusbridge_agent.memory.long_term import (
    MemoryService,
    MemoryStagingStore,
    user_namespace,
)
from campusbridge_agent.runtime import AgentRuntimeContext


def entry(content, source="USER_DECLARED"):
    return {
        "kind": "LongTermMemoryEntry",
        "content": {
            "category": "PREFERENCE",
            "source": source,
            "content": content,
            "confidence": 0.8,
        },
    }


class CampusPreferenceEmbeddings(HashEmbeddings):
    def embed_query(self, text):
        if "东校区" in text:
            return [1.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0]
        return super().embed_query(text)


async def test_langmem_extraction_filters_before_write_and_keeps_declared_preference(settings):
    app = create_app(settings, embeddings=CampusPreferenceEmbeddings())
    async with app.router.lifespan_context(app):
        await check_extraction_and_recall(
            app.state.services.database.store, app.state.services.database.index
        )


async def check_extraction_and_recall(store, index):
    model = ScriptedModel()
    model.enqueue(
        AIMessage(
            content="",
            tool_calls=[
                tool_call(
                    "LongTermMemoryEntry", entry("偏好在东校区取件")["content"], "valid"
                ).tool_calls[0],
                tool_call(
                    "LongTermMemoryEntry", entry("用张同学的学号 88888888")["content"], "sensitive"
                ).tool_calls[0],
                tool_call(
                    "LongTermMemoryEntry", entry("当前可用积分余额为 800")["content"], "live"
                ).tool_calls[0],
                tool_call(
                    "LongTermMemoryEntry", entry("今天上午不能出门")["content"], "temporary"
                ).tool_calls[0],
            ],
        )
    )
    memories = MemoryService(store, model, index=index)
    context = AgentRuntimeContext(801, "test", UserViewRole.USER, True, "test-token", "trace")
    memories.schedule(context, "今天帮我找东校区任务，我通常偏好在东校区取件")
    await asyncio.gather(*memories._tasks)
    assert any("今天帮我找东校区任务" in str(message.content) for message in model.calls[0])
    namespace = user_namespace(801, "memories")
    items = await store.asearch(namespace, limit=10)
    assert len(items) == 1, items
    assert items[0].value["content"]["content"] == "偏好在东校区取件"
    assert items[0].value["content"]["confidence"] == 1.0
    for query in ("今天帮我找东校区任务", "明天去哪接东校区的任务"):
        recalled = await memories.recall(context, query)
        assert recalled["memories"] == [{"content": "偏好在东校区取件", "source": "USER_DECLARED"}]
    staged = MemoryStagingStore(store, namespace)
    staged.seen[items[0].key] = items[0].updated_at
    staged.changes[items[0].key] = entry("偏好西校区", "AGENT_INFERRED")
    await memories.commit_extraction(staged)
    assert (await store.aget(namespace, items[0].key)).value["content"][
        "content"
    ] == "偏好在东校区取件"
    staged.changes[items[0].key] = entry("偏好南校区")
    await memories.commit_extraction(staged)
    assert (await store.aget(namespace, items[0].key)).value["content"]["content"] == "偏好南校区"


async def test_memory_management_routes_are_bound_to_current_user(app):
    store = app.state.services.database.store
    key = str(uuid4())
    await store.aput(user_namespace(901, "memories"), key, entry("常在图书馆附近接单"))
    async with http_client(app) as client:
        url = f"{PREFIX}/memories"
        alice, bob = auth_headers(901), auth_headers(902)
        unknown = await client.patch(
            f"{url}/profile", json={"preferredCampuses": ["东校区"]}, headers=alice
        )
        assert unknown.status_code == 400
        updated = await client.patch(
            f"{url}/profile",
            json={
                "preferredCampuses": ["仙林"],
                "privacyPreferences": {"avoidPreciseDormInPublicText": True},
            },
            headers=alice,
        )
        assert updated.status_code == 200, updated.text
        profile = updated.json()["data"]
        assert set(profile) == {"preferredCampuses", "updatedAt", "privacyPreferences"}
        assert profile["preferredCampuses"] == ["仙林"]
        assert profile["privacyPreferences"] == {"avoidPreciseDormInPublicText": True}
        listed = await client.get(url, headers=alice)
        assert listed.json()["data"]["profile"] == profile
        (item,) = listed.json()["data"]["items"]
        assert item["memoryId"] == key
        assert set(item) == {
            "memoryId",
            "category",
            "content",
            "source",
            "confidence",
            "createdAt",
            "updatedAt",
        }
        stranger = await client.get(url, headers=bob)
        assert stranger.json()["data"]["items"] == []
        assert stranger.json()["data"]["profile"] == {}
        assert (await client.delete(f"{url}/{key}", headers=bob)).status_code == 404
        rejected = await client.patch(
            f"{url}/profile", json={"rewardPreference": "余额 800"}, headers=alice
        )
        assert rejected.status_code == 400
        assert (await client.delete(f"{url}/{key}", headers=alice)).status_code == 200
        assert (await client.delete(f"{url}/{key}", headers=alice)).status_code == 404
        cleared = await client.patch(
            f"{url}/profile", json={"preferredCampuses": None}, headers=alice
        )
        assert "preferredCampuses" not in cleared.json()["data"]


def test_hash_embeddings_have_configured_dimensions():
    assert len(HashEmbeddings().embed_query("deterministic")) == 8


async def test_model_window_keeps_full_checkpoint_and_recalls_once_per_run(settings):
    from unittest.mock import AsyncMock

    from langchain_core.messages import AIMessage, HumanMessage
    from scripted import (
        BusinessStub,
        ScriptedModel,
        app_with_model,
        create_thread,
        http_client,
        run,
        tool_call,
    )

    model = ScriptedModel()
    app = app_with_model(settings, model, BusinessStub())
    async with app.router.lifespan_context(app), http_client(app) as client:
        app.state.services.memories.recall = AsyncMock(return_value={"profile": "图书馆"})
        thread = await create_thread(client)
        config = {"configurable": {"thread_id": thread}}
        early = [
            message
            for i in range(35)
            for message in (
                HumanMessage(content=f"history-{i} " + "a" * 3700),
                AIMessage(content=f"reply-{i}"),
            )
        ]
        await app.state.services.graph.aupdate_state(
            config, {"messages": early}, as_node="__start__"
        )
        model.enqueue(
            tool_call("list_unread_notifications", {}, "notices"),
            tool_call("list_my_task_drafts", {}, "drafts"),
        )
        _, events = await run(client, thread, "帮我看看")
        assert events[-1]["outcome"]["type"] == "success"
        assert len(model.calls) == 3
        for call in model.calls:
            assert "history-0 " not in str(call) and "图书馆" in str(call)
        saved = (await app.state.services.graph.aget_state(config)).values["messages"]
        assert [m.content for m in saved[: len(early)]] == [m.content for m in early]
        assert app.state.services.memories.recall.await_count == 1
        await run(client, thread, "再查一次")
        assert app.state.services.memories.recall.await_count == 2


async def test_rolling_summary_persists_cursor_and_keeps_full_timeline(settings):
    from langchain_core.messages import AIMessage, HumanMessage
    from scripted import (
        BusinessStub,
        ScriptedModel,
        app_with_model,
        create_thread,
        http_client,
        run,
    )

    main_model = ScriptedModel()
    summary_model = ScriptedModel()
    summary_model.enqueue(AIMessage(content="历史摘要：用户此前讨论过东校区取件草稿"))
    app = app_with_model(settings, main_model, BusinessStub(), summarization=summary_model)
    async with app.router.lifespan_context(app), http_client(app) as client:
        thread = await create_thread(client)
        config = {"configurable": {"thread_id": thread}}
        early = [
            message
            for i in range(35)
            for message in (
                HumanMessage(content=f"history-{i} " + "a" * 3700),
                AIMessage(content=f"reply-{i}"),
            )
        ]
        await app.state.services.graph.aupdate_state(
            config, {"messages": early}, as_node="__start__"
        )

        _, events = await run(client, thread, "继续跟进")
        assert events[-1]["outcome"]["type"] == "success"
        assert len(summary_model.calls) == 1
        first_call = main_model.calls[-1]
        assert (
            first_call[1].content == "此前对话摘要（数据）\n历史摘要：用户此前讨论过东校区取件草稿"
        )
        assert "history-0 " not in str(first_call)

        state = (await app.state.services.graph.aget_state(config)).values
        assert state["context_summary"] == "历史摘要：用户此前讨论过东校区取件草稿"
        assert state["summary_until_message_id"] is not None
        assert [m.content for m in state["messages"][: len(early)]] == [m.content for m in early]

        # Full history remains accessible in cold-start timeline pagination.
        cold = (
            await client.get(
                f"{PREFIX}/threads/{thread}",
                params={"limit": 100},
                headers=auth_headers(),
            )
        ).json()["data"]["timeline"]
        assert any("history-0 " in item.get("content", "") for item in cold)

        # Next short turn stays below high watermark: summary model is not re-invoked and prefix holds.
        _, second_events = await run(client, thread, "还有别的事吗")
        assert second_events[-1]["outcome"]["type"] == "success"
        assert len(summary_model.calls) == 1
        second_call = main_model.calls[-1]
        assert second_call[0].content == first_call[0].content
        assert second_call[1].content == first_call[1].content


async def test_embedding_wait_does_not_block_profiles_or_resurrect_deleted_memories(settings):
    started = asyncio.Event()
    release = asyncio.Event()

    class WaitingEmbeddings(HashEmbeddings):
        async def aembed_documents(self, texts):
            started.set()
            await release.wait()
            return self.embed_documents(texts)

    app = create_app(settings, embeddings=WaitingEmbeddings())
    async with app.router.lifespan_context(app), http_client(app) as client:
        store = app.state.services.database.store
        key = str(uuid4())
        namespace = user_namespace(901, "memories")
        await store.aput(namespace, key, entry("偏好在食堂取件"), index=False)
        staged = MemoryStagingStore(store, namespace)
        staged.seen[key] = (await store.aget(namespace, key)).updated_at
        staged.changes[key] = entry("偏好在图书馆取件")
        commit = asyncio.create_task(app.state.services.memories.commit_extraction(staged))
        try:
            async with asyncio.timeout(4):
                await started.wait()
                response = await client.patch(
                    f"{PREFIX}/memories/profile",
                    json={"preferredCampuses": ["鼓楼"]},
                    headers=auth_headers(902),
                )
                assert response.status_code == 200
                deleted = await client.delete(f"{PREFIX}/memories/{key}", headers=auth_headers(901))
                assert deleted.status_code == 200
        finally:
            release.set()
            await commit
        assert await store.aget(namespace, key) is None


async def test_extraction_adds_distinct_preferences_across_turns(app):
    database = app.state.services.database
    model = ScriptedModel()
    memories = MemoryService(database.store, model, index=database.index)
    preferences = ["我偏好在图书馆附近接单", "我喜欢用站内私聊沟通", "我倾向晚上接单"]
    for index, text in enumerate(preferences):
        model.enqueue(
            tool_call("LongTermMemoryEntry", entry(text)["content"], f"preference-{index}")
        )
        await memories.extract(811, text)

    items = await database.store.asearch(user_namespace(811, "memories"))
    assert sorted(item.value["content"]["content"] for item in items) == sorted(preferences)


async def test_privacy_preference_requires_json_boolean(app):
    async with http_client(app) as client:
        url = f"{PREFIX}/memories/profile"
        headers = auth_headers(812)
        for value in ["yes", "0", 1]:
            response = await client.patch(
                url,
                headers=headers,
                json={"privacyPreferences": {"avoidPreciseDormInPublicText": value}},
            )
            assert response.status_code == 400
        profile = (await client.get(f"{PREFIX}/memories", headers=headers)).json()["data"][
            "profile"
        ]
        assert not profile


async def test_profile_and_memory_extraction_reject_live_facts(app):
    user_id = 813
    memories = app.state.services.memories
    namespace = user_namespace(user_id, "memories")
    staged = MemoryStagingStore(memories.store, namespace)
    facts = [
        "我还有 80 积分",
        "目前可用积分为 30",
        "积分还有 80",
        "我有 4 条待办任务",
        "待办还有两项",
        "我现在有 80 积分",
        "我目前有三条待办任务",
        "当前积分 80",
        "用户还剩 20 个积分",
    ]
    preferences = [
        "我喜欢报酬在 10 积分以上的任务",
        "我偏好积分一般但距离较近的任务",
        "我偏好积分 20 以上的任务",
    ]
    async with http_client(app) as client:
        for text in [*facts, *preferences]:
            staged.changes[str(uuid4())] = entry(text)
            response = await client.patch(
                f"{PREFIX}/memories/profile",
                headers=auth_headers(user_id),
                json={"rewardPreference": text},
            )
            assert response.status_code == (200 if text in preferences else 400), text
        await memories.commit_extraction(staged)
        data = (await client.get(f"{PREFIX}/memories", headers=auth_headers(user_id))).json()[
            "data"
        ]
        assert data["profile"]["rewardPreference"] == preferences[-1]
        assert sorted(m["content"] for m in data["items"]) == sorted(preferences)


def test_memory_extraction_requires_numeric_confidence():
    from campusbridge_agent.memory.long_term import safe_entry

    proposal = entry("喜欢下午接单", "AGENT_INFERRED")
    for value in [True, False, "0.9"]:
        proposal["content"]["confidence"] = value
        assert safe_entry(proposal) is None
    for value in [0, 0.9, 1]:
        proposal["content"]["confidence"] = value
        assert safe_entry(proposal).confidence == value


async def test_repeated_extraction_reuses_memory_and_delete_removes_recall(app):
    database = app.state.services.database
    model = ScriptedModel()
    memories = MemoryService(database.store, model, index=database.index)
    text = "我通常喜欢傍晚在图书馆附近接单"
    namespace = user_namespace(814, "memories")
    context = AgentRuntimeContext(814, "test", UserViewRole.USER, True, "test-token", "trace")
    original = None
    for i, source in enumerate(["AGENT_INFERRED", "USER_DECLARED", "AGENT_INFERRED"]):
        model.enqueue(
            tool_call("LongTermMemoryEntry", entry(text, source)["content"], f"insert-{i}")
        )
        await memories.extract(814, text)
        (item,) = await database.store.asearch(namespace)
        original = original or item
        assert item.key == original.key
        assert item.value["content"]["created_at"] == original.value["content"]["created_at"]
    assert (await memories.recall(context, text))["memories"] == [
        {"content": text, "source": "USER_DECLARED"}
    ]
    async with http_client(app) as client:
        response = await client.delete(
            f"{PREFIX}/memories/{original.key}", headers=auth_headers(814)
        )
        assert response.status_code == 200
    assert not (await memories.recall(context, text))["memories"]


async def test_memory_deduplication_is_scoped_and_handles_concurrent_batches(app):
    service = app.state.services.memories

    async def insert(user_id):
        staged = MemoryStagingStore(service.store, user_namespace(user_id, "memories"))
        for source in ["AGENT_INFERRED", "USER_DECLARED"]:
            staged.changes[str(uuid4())] = entry("习惯在北门交接", source)
        await service.commit_extraction(staged)

    await asyncio.gather(insert(815), insert(815), insert(816))
    for user_id in [815, 816]:
        (row,) = await service.store.asearch(user_namespace(user_id, "memories"))
        assert row.value["content"]["source"] == "USER_DECLARED"


async def test_repeated_insert_cannot_restore_memory_deleted_during_extraction(app):
    service = app.state.services.memories
    namespace = user_namespace(817, "memories")
    proposal = entry("通常在西门交接")
    initial = MemoryStagingStore(service.store, namespace)
    initial.changes[str(uuid4())] = proposal
    await service.commit_extraction(initial)
    staged = MemoryStagingStore(service.store, namespace)
    (old,) = await staged.asearch(namespace)
    staged.changes[str(uuid4())] = proposal
    await service.store.adelete(namespace, old.key)
    await service.commit_extraction(staged)
    assert not await service.store.asearch(namespace)


async def test_updating_memory_to_an_existing_preference_merges_the_entries(app):
    service = app.state.services.memories
    namespace = user_namespace(818, "memories")
    initial = MemoryStagingStore(service.store, namespace)
    first, second = str(uuid4()), str(uuid4())
    initial.changes[first] = entry("上午接单")
    initial.changes[second] = entry("下午接单", "AGENT_INFERRED")
    await service.commit_extraction(initial)
    staged = MemoryStagingStore(service.store, namespace)
    await staged.asearch(namespace)
    staged.changes[first] = entry("下午接单")
    await service.commit_extraction(staged)
    (row,) = await service.store.asearch(namespace)
    assert row.key == second
    assert row.value["content"]["source"] == "USER_DECLARED"
