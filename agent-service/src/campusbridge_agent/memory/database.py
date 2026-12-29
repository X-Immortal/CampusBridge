from collections.abc import AsyncIterator
from contextlib import asynccontextmanager
from dataclasses import dataclass

from langgraph.checkpoint.postgres.aio import AsyncPostgresSaver
from langgraph.checkpoint.serde.jsonplus import JsonPlusSerializer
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


@dataclass(frozen=True)
class Database:
    pool: AsyncConnectionPool[AsyncConnection[DictRow]]
    checkpointer: AsyncPostgresSaver
    engine: AsyncEngine


@asynccontextmanager
async def open_database(
    settings: Settings,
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
            async with pool.connection() as connection:
                await connection.execute("CREATE EXTENSION IF NOT EXISTS vector")
            checkpointer = AsyncPostgresSaver(
                pool, serde=JsonPlusSerializer(allowed_msgpack_modules=[TaskDetailViewMyRole])
            )
            await checkpointer.setup()
            yield Database(pool, checkpointer, engine)
    finally:
        await engine.dispose()
