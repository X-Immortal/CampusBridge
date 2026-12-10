from collections.abc import AsyncIterator

from fastapi import Request
from psycopg import AsyncConnection

from campusbridge_agent.api.dependencies import Runtime
from campusbridge_agent.api.responses import ApiError
from campusbridge_agent.memory.database import sqlalchemy_url


async def exclusive_thread(request: Request, context: Runtime) -> AsyncIterator[None]:
    if not await request.app.state.threads.get(context):
        raise ApiError(404, "RESOURCE_NOT_FOUND", "会话不存在")
    dsn = sqlalchemy_url(request.app.state.settings).set(drivername="postgresql")
    # Session advisory lock spans graph streaming without leaving a transaction open.
    async with await AsyncConnection.connect(
        dsn.render_as_string(hide_password=False),
        autocommit=True,
        connect_timeout=3,
    ) as connection:
        cursor = await connection.execute(
            "SELECT pg_try_advisory_lock(hashtextextended(%s, 63193))",
            (context.thread_id,),
        )
        locked = await cursor.fetchone()
        if not locked[0]:
            raise ApiError(409, "RUN_ALREADY_ACTIVE", "此会话正在处理另一项操作")
        if not await request.app.state.threads.get(context):
            raise ApiError(404, "RESOURCE_NOT_FOUND", "会话不存在")
        yield
