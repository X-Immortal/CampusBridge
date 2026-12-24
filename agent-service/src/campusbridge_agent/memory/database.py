from collections.abc import AsyncIterator, Sequence
from contextlib import asynccontextmanager
from contextvars import ContextVar
from dataclasses import dataclass

from langchain_core.embeddings import Embeddings
from langgraph.checkpoint.postgres.aio import AsyncPostgresSaver
from langgraph.checkpoint.serde.jsonplus import JsonPlusSerializer
from langgraph.store.postgres.aio import AsyncPostgresStore
from langgraph.store.postgres.base import PostgresIndexConfig
from psycopg import AsyncConnection
from psycopg.rows import DictRow, dict_row
from psycopg_pool import AsyncConnectionPool
from sqlalchemy.engine import URL, make_url
from sqlalchemy.ext.asyncio import AsyncEngine, create_async_engine

from campusbridge_agent.clients.generated.models.task_detail_view_my_role import (
    TaskDetailViewMyRole,
)
from campusbridge_agent.config import Settings


def sqlalchemy_url(settings: Settings) -> URL:
    return make_url(str(settings.agent_database_url)).set(drivername="postgresql+psycopg")


class MemoryIndex:
    """Prepare vectors before LangGraph borrows a PostgreSQL connection."""

    def __init__(self, provider: Embeddings) -> None:
        self.provider = provider
        self._prepared: ContextVar[dict[str, list[float]] | None] = ContextVar(
            "prepared_vectors", default=None
        )

    @asynccontextmanager
    async def prepare(self, texts: list[str]) -> AsyncIterator[None]:
        vectors = await self.provider.aembed_documents(texts)
        token = self._prepared.set(dict(zip(texts, vectors, strict=True)))
        try:
            yield
        finally:
            self._prepared.reset(token)

    async def embed(self, texts: Sequence[str]) -> list[list[float]]:
        prepared = self._prepared.get()
        if prepared is None:
            return await self.provider.aembed_documents(list(texts))
        return [prepared[text] for text in texts]


@dataclass(frozen=True)
class Database:
    pool: AsyncConnectionPool[AsyncConnection[DictRow]]
    checkpointer: AsyncPostgresSaver
    store: AsyncPostgresStore
    engine: AsyncEngine
    index: MemoryIndex | None


@asynccontextmanager
async def open_database(
    settings: Settings,
    embeddings: Embeddings | None,
) -> AsyncIterator[Database]:
    url = sqlalchemy_url(settings)
    engine = create_async_engine(url)
    dsn = url.set(drivername="postgresql").render_as_string(hide_password=False)
    try:
        async with AsyncConnectionPool[AsyncConnection[DictRow]](
            dsn,
            open=False,
            min_size=1,
            max_size=10,
            kwargs={"autocommit": True, "prepare_threshold": 0, "row_factory": dict_row},
        ) as pool:
            vectors = MemoryIndex(embeddings) if embeddings else None
            index: PostgresIndexConfig | None = (
                {"dims": settings.embedding_dims, "embed": vectors.embed, "fields": ["content"]}
                if vectors
                else None
            )
            async with pool.connection() as connection:
                await connection.execute("CREATE EXTENSION IF NOT EXISTS vector")
            checkpointer = AsyncPostgresSaver(
                pool, serde=JsonPlusSerializer(allowed_msgpack_modules=[TaskDetailViewMyRole])
            )
            await checkpointer.setup()
            async with AsyncPostgresStore(pool, index=index) as store:
                await store.setup()
                yield Database(pool, checkpointer, store, engine, vectors)
    finally:
        await engine.dispose()
