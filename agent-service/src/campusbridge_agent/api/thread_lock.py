from collections.abc import AsyncIterator

from fastapi import Request

from campusbridge_agent.api.dependencies import Runtime
from campusbridge_agent.errors import AgentErrorCode, ApiError
from campusbridge_agent.memory.database import Database


async def exclusive_thread(request: Request, context: Runtime) -> AsyncIterator[None]:
    if not await request.app.state.threads.get(context):
        raise ApiError(AgentErrorCode.RESOURCE_NOT_FOUND, "会话不存在")
    database: Database = request.app.state.database
    # The session lock spans streaming without holding a transaction open.
    async with database.lock_pool.connection() as connection:
        try:
            cursor = await connection.execute(
                "SELECT pg_try_advisory_lock(hashtextextended(%s, 63193))",
                (context.thread_id,),
            )
            row = await cursor.fetchone()
        except BaseException:
            # Acquisition may have reached PostgreSQL before cancellation or I/O failure.
            await connection.close()
            raise
        if not row or not row[0]:
            raise ApiError(AgentErrorCode.RUN_ALREADY_ACTIVE, "此会话正在处理另一项操作")
        try:
            if not await request.app.state.threads.get(context):
                raise ApiError(AgentErrorCode.RESOURCE_NOT_FOUND, "会话不存在")
            yield
        finally:
            try:
                await connection.execute(
                    "SELECT pg_advisory_unlock(hashtextextended(%s, 63193))",
                    (context.thread_id,),
                )
            except BaseException:
                await connection.close()
                raise
