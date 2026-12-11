import asyncio
from uuid import uuid4

from langchain_core.messages import AIMessage
from scripted import PREFIX, ScriptedModel, http_client, tool_call
from support import HashEmbeddings, auth_headers

from campusbridge_agent.auth import AgentRuntimeContext
from campusbridge_agent.main import create_app
from campusbridge_agent.memory.long_term import (
    MemoryService,
    MemoryStagingStore,
    user_namespace,
)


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
        await check_extraction_and_recall(app.state.database.store)


async def check_extraction_and_recall(store):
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
    memories = MemoryService(store, model, vector_search=True)
    context = AgentRuntimeContext(801, "test", "USER", True, "test-token", "trace")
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
    await memories.commit_extraction(namespace, staged)
    assert (await store.aget(namespace, items[0].key)).value["content"][
        "content"
    ] == "偏好在东校区取件"
    staged.changes[items[0].key] = entry("偏好南校区")
    await memories.commit_extraction(namespace, staged)
    assert (await store.aget(namespace, items[0].key)).value["content"]["content"] == "偏好南校区"


async def test_memory_management_routes_are_bound_to_current_user(app):
    store = app.state.database.store
    key = str(uuid4())
    await store.aput(user_namespace(901, "memories"), key, entry("常在图书馆附近接单"))
    async with http_client(app) as client:
        url = f"{PREFIX}/memories"
        alice, bob = auth_headers(901), auth_headers(902)
        updated = await client.patch(
            f"{url}/profile",
            json={
                "preferredCampuses": ["东校区"],
                "privacyPreferences": {"avoidPreciseDormInPublicText": True},
            },
            headers=alice,
        )
        assert updated.status_code == 200, updated.text
        profile = updated.json()["data"]
        assert set(profile) == {"preferredCampuses", "updatedAt", "privacyPreferences"}
        assert profile["preferredCampuses"] == ["东校区"]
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
