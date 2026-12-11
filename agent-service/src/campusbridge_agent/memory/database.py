from collections.abc import AsyncIterator
from contextlib import asynccontextmanager
from dataclasses import dataclass

from langchain_core.embeddings import Embeddings
from langgraph.checkpoint.postgres.aio import AsyncPostgresSaver
from langgraph.store.postgres.aio import AsyncPostgresStore
from langgraph.store.postgres.base import PostgresIndexConfig
from psycopg import AsyncConnection
from psycopg.rows import DictRow, TupleRow, dict_row
from psycopg_pool import AsyncConnectionPool
from sqlalchemy.engine import URL, make_url
from sqlalchemy.ext.asyncio import AsyncEngine, create_async_engine

from campusbridge_agent.config import Settings


def sqlalchemy_url(settings: Settings) -> URL:
    return make_url(str(settings.agent_database_url)).set(drivername="postgresql+psycopg")


@dataclass(frozen=True)
class Database:
    pool: AsyncConnectionPool[AsyncConnection[DictRow]]
    lock_pool: AsyncConnectionPool[AsyncConnection[TupleRow]]
    checkpointer: AsyncPostgresSaver
    store: AsyncPostgresStore
    engine: AsyncEngine


@asynccontextmanager
async def open_database(
    settings: Settings,
    embeddings: Embeddings | None,
) -> AsyncIterator[Database]:
    url = sqlalchemy_url(settings)
    engine = create_async_engine(url)
    dsn = url.set(drivername="postgresql").render_as_string(hide_password=False)
    try:
        async with (
            AsyncConnectionPool[AsyncConnection[DictRow]](
                dsn,
                open=False,
                min_size=1,
                max_size=10,
                kwargs={"autocommit": True, "prepare_threshold": 0, "row_factory": dict_row},
            ) as pool,
            AsyncConnectionPool[AsyncConnection[TupleRow]](
                dsn,
                open=False,
                min_size=1,
                max_size=4,
                timeout=3,
                kwargs={"autocommit": True, "connect_timeout": 3},
            ) as lock_pool,
        ):
            index: PostgresIndexConfig | None = (
                {"dims": settings.embedding_dims, "embed": embeddings, "fields": ["content"]}
                if embeddings
                else None
            )
            # Serialize framework migrations when multiple service processes start together.
            async with pool.connection() as connection:
                await connection.execute("SELECT pg_advisory_lock(846211070)")
                try:
                    await connection.execute("CREATE EXTENSION IF NOT EXISTS vector")
                    await AsyncPostgresSaver(connection).setup()
                    await AsyncPostgresStore(connection, index=index).setup()
                finally:
                    await connection.execute("SELECT pg_advisory_unlock(846211070)")
            async with AsyncPostgresStore(pool, index=index) as store:
                yield Database(pool, lock_pool, AsyncPostgresSaver(pool), store, engine)
    finally:
        await engine.dispose()
