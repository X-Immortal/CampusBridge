import asyncio
import logging
import os
from collections.abc import AsyncGenerator, Awaitable, Callable
from contextlib import asynccontextmanager
from datetime import datetime
from typing import TYPE_CHECKING, Annotated
from uuid import UUID

from langchain.tools import tool
from langchain_core.embeddings import Embeddings
from langchain_core.language_models import BaseChatModel
from langchain_core.tools import BaseTool, ToolException
from pydantic import BaseModel, Field, StringConstraints

from campusbridge_agent.config import Settings
from campusbridge_agent.errors import AgentError, AgentErrorCode
from campusbridge_agent.memory.extraction import MemoryExtraction
from campusbridge_agent.memory.middleware import MemoryMiddleware
from campusbridge_agent.runtime import AgentGraph, AgentToolRuntime, PreparedRun
from campusbridge_agent.schemas import JsonObject
from campusbridge_agent.settings import AccountSettings

if TYPE_CHECKING:
    from mem0 import AsyncMemory

logger = logging.getLogger(__name__)

BACKGROUND_QUERY = (
    "用户的个人背景、生活环境、所在校区、日常活动范围、专业技能、时间安排、"
    "兴趣爱好、长期偏好、生活习惯及长期需求。"
)

INSTRUCTIONS = """用用户的语言记录有助于今后校园协作的生活环境、技能、时间安排、偏好、习惯、长期需求和经历。
结合发言人、时间和上下文，区分用户事实、临时条件和助手建议。经历保留时间和情境。
以本批新增对话为依据，按用户最新表述理解更正和遗忘要求。已有记忆和近期对话只提供背景。"""

type MemoryText = Annotated[str, StringConstraints(strip_whitespace=True, min_length=1)]


class MemoryView(BaseModel):
    memory_id: UUID = Field(validation_alias="id")
    content: str = Field(validation_alias="memory")
    created_at: datetime
    updated_at: datetime | None = None


async def memory_request[T](request: Awaitable[T], *, writing: bool = False) -> T:
    """Turn failures at the Mem0 boundary into tool results."""
    try:
        return await request
    except Exception as exc:
        logger.warning("Mem0 request failed error_type=%s", type(exc).__name__)
        reason = "长期记忆服务请求超时" if isinstance(exc, TimeoutError) else "长期记忆服务调用失败"
        if writing:
            reason += "，本次修改可能已生效"
        raise ToolException(reason) from exc


def connect_memory(
    settings: Settings, model: BaseChatModel, embeddings: Embeddings
) -> "AsyncMemory":
    # Mem0 reads this flag at import time.
    os.environ["MEM0_TELEMETRY"] = "false"
    from mem0 import AsyncMemory

    # Mem0 logs extracted facts on this logger.
    logging.getLogger("mem0.memory.main").disabled = True
    client = AsyncMemory.from_config(
        {
            "llm": {"provider": "langchain", "config": {"model": model}},
            "embedder": {"provider": "langchain", "config": {"model": embeddings}},
            "vector_store": {
                "provider": "pgvector",
                "config": {
                    "collection_name": "agent_memories",
                    "connection_string": str(settings.agent_database_url.get_secret_value()),
                    "embedding_model_dims": settings.embedding_dims,
                    "hnsw": False,
                },
            },
            "custom_instructions": INSTRUCTIONS,
            "history_db_path": ":memory:",
        }
    )
    # Resolve the lazy entity store once, so all writes share the same two pools.
    _ = client.entity_store
    return client


class MemoryService:
    def __init__(self, client: "AsyncMemory | None", accounts: AccountSettings) -> None:
        self.client = client
        self.accounts = accounts
        self._extraction: MemoryExtraction | None = None

    @classmethod
    async def open(
        cls,
        settings: Settings,
        model: BaseChatModel | None,
        embeddings: Embeddings | None,
        accounts: AccountSettings,
    ) -> "MemoryService":
        client = None
        if model and embeddings:
            client = await asyncio.to_thread(connect_memory, settings, model, embeddings)
        return cls(client, accounts)

    def middleware(self) -> list[MemoryMiddleware]:
        return [MemoryMiddleware(self)] if self.client else []

    @asynccontextmanager
    async def background(
        self, settings: Settings, graph: AgentGraph
    ) -> AsyncGenerator[Callable[[PreparedRun], Awaitable[None]] | None]:
        if not self.client:
            yield None
            return
        async with asyncio.TaskGroup() as tasks:
            scheduler = MemoryExtraction(settings, self, graph, tasks)
            self._extraction = scheduler
            self.accounts.on_memory_disabled = scheduler.discard
            try:
                yield scheduler.on_finish
            finally:
                self.accounts.on_memory_disabled = None
                self._extraction = None
                scheduler.stop()

    async def enabled(self, user_id: UUID) -> bool:
        try:
            return (await self.accounts.memory(user_id)).enabled
        except Exception as exc:
            logger.warning("Memory settings unavailable error_type=%s", type(exc).__name__)
            return False

    async def close(self) -> None:
        if self.client:
            self.client.close()
            for store in (self.client.vector_store, self.client.entity_store):
                await asyncio.to_thread(store.connection_pool.close)

    def configured(self) -> "AsyncMemory":
        if not self.client:
            raise AgentError(AgentErrorCode.SERVICE_UNAVAILABLE, "长期记忆尚未配置")
        return self.client

    async def _search(self, user_id: UUID, query: str, *, top_k: int) -> list[MemoryView]:
        result = await memory_request(
            self.configured().search(query, filters={"user_id": str(user_id)}, top_k=top_k)
        )
        return [
            MemoryView.model_validate(row)
            for row in result["results"]
            if row["user_id"] == str(user_id)
        ]

    async def recall(self, user_id: UUID) -> list[MemoryView]:
        if not self.client or not await self.enabled(user_id):
            return []
        return await self._search(user_id, BACKGROUND_QUERY, top_k=10)

    async def clear(self, user_id: UUID) -> None:
        client = self.configured()
        async with self.accounts.memory_lock(user_id):
            await client.delete_all(user_id=str(user_id))
            if self._extraction:
                self._extraction.discard(user_id)
            await self.accounts.mark_memory_cleared(user_id)
            # Mem0 logs individual deletion failures but still returns a success message.
            remaining = await client.get_all(filters={"user_id": str(user_id)}, top_k=1)
            if remaining["results"]:
                raise AgentError(AgentErrorCode.SERVICE_UNAVAILABLE, "部分长期记忆未能清空，请重试")

    async def _require_enabled(self, user_id: UUID) -> "AsyncMemory":
        if not (await self.accounts.memory(user_id)).enabled:
            raise ToolException("账号已关闭长期记忆")
        return self.configured()

    async def _owned(self, user_id: UUID, key: str) -> "AsyncMemory":
        client = await self._require_enabled(user_id)
        row = await memory_request(client.get(key))
        if not row or row["user_id"] != str(user_id):
            raise ToolException("未找到这条记忆")
        return client

    def tools(self) -> list[BaseTool]:
        @tool
        async def search_memories(
            query: MemoryText, runtime: AgentToolRuntime
        ) -> dict[str, list[JsonObject]]:
            """查找本账号的长期记忆，返回记忆编号、内容和时间。"""
            user_id = runtime.context.user_id
            await self._require_enabled(user_id)
            items = await self._search(user_id, query, top_k=5)
            return {"memories": [item.model_dump(mode="json") for item in items]}

        @tool
        async def add_memory(content: MemoryText, runtime: AgentToolRuntime) -> JsonObject:
            """直接保存一条整理好的长期记忆。"""
            user_id = runtime.context.user_id
            async with self.accounts.memory_lock(user_id):
                client = await self._require_enabled(user_id)
                return await memory_request(
                    client.add(content, user_id=str(user_id), infer=False), writing=True
                )

        @tool
        async def update_memory(
            memory_id: UUID, content: MemoryText, runtime: AgentToolRuntime
        ) -> dict[str, str]:
            """用新内容纠正指定记忆。"""
            user_id, key = runtime.context.user_id, str(memory_id)
            async with self.accounts.memory_lock(user_id):
                client = await self._owned(user_id, key)
                return await memory_request(client.update(key, text=content), writing=True)

        @tool
        async def delete_memory(memory_id: UUID, runtime: AgentToolRuntime) -> dict[str, str]:
            """删除本账号的指定记忆。"""
            user_id, key = runtime.context.user_id, str(memory_id)
            async with self.accounts.memory_lock(user_id):
                client = await self._owned(user_id, key)
                return await memory_request(client.delete(key), writing=True)

        tools = [search_memories, add_memory, update_memory, delete_memory]
        for action in tools:
            action.handle_tool_error = True
        return tools
