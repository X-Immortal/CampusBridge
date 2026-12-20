from datetime import datetime
from uuid import uuid4

from sqlalchemy import func, insert, select, update
from sqlalchemy.ext.asyncio import AsyncEngine
from sqlalchemy.sql import ColumnElement

from campusbridge_agent.auth import AgentRuntimeContext
from campusbridge_agent.memory.schema import ThreadStatus, threads
from campusbridge_agent.schemas import ApiModel


class ThreadView(ApiModel):
    thread_id: str
    title: str | None
    active_draft_id: int | None
    status: ThreadStatus
    last_message_preview: str | None
    created_at: datetime
    updated_at: datetime


class Threads:
    def __init__(self, engine: AsyncEngine) -> None:
        self.engine = engine

    def _owned(self, context: AgentRuntimeContext) -> tuple[ColumnElement[bool], ...]:
        return (
            threads.c.user_id == context.user_id,
            threads.c.status == ThreadStatus.ACTIVE,
        )

    async def create(
        self, context: AgentRuntimeContext, title: str | None, draft_id: int | None = None
    ) -> ThreadView:
        statement = (
            insert(threads)
            .values(
                thread_id=f"th_{uuid4().hex}",
                user_id=context.user_id,
                title=title,
                active_draft_id=draft_id,
            )
            .returning(threads)
        )
        async with self.engine.begin() as connection:
            row = (await connection.execute(statement)).mappings().one()
        return ThreadView.model_validate(row)

    async def list(self, context: AgentRuntimeContext, page: int, size: int) -> dict:
        statement = (
            select(threads)
            .where(*self._owned(context))
            .order_by(
                threads.c.updated_at.desc(),
                threads.c.thread_id.desc(),
            )
            .offset((page - 1) * size)
            .limit(size + 1)
        )
        async with self.engine.connect() as connection:
            rows = (await connection.execute(statement)).mappings().all()
        return {
            "items": [ThreadView.model_validate(row) for row in rows[:size]],
            "page": page,
            "size": size,
            "hasMore": len(rows) > size,
        }

    async def get(self, context: AgentRuntimeContext) -> ThreadView | None:
        statement = select(threads).where(
            *self._owned(context),
            threads.c.thread_id == context.thread_id,
        )
        async with self.engine.connect() as connection:
            row = (await connection.execute(statement)).mappings().one_or_none()
        return ThreadView.model_validate(row) if row else None

    async def archive(self, context: AgentRuntimeContext) -> bool:
        statement = (
            update(threads)
            .where(
                *self._owned(context),
                threads.c.thread_id == context.thread_id,
            )
            .values(status=ThreadStatus.ARCHIVED, updated_at=func.now())
            .returning(threads.c.thread_id)
        )
        async with self.engine.begin() as connection:
            return (await connection.execute(statement)).scalar_one_or_none() is not None

    async def set_active_draft(self, context: AgentRuntimeContext, draft_id: int | None) -> None:
        statement = (
            update(threads)
            .where(
                *self._owned(context),
                threads.c.thread_id == context.thread_id,
            )
            .values(active_draft_id=draft_id, updated_at=func.now())
        )
        async with self.engine.begin() as connection:
            await connection.execute(statement)

    async def touch(self, context: AgentRuntimeContext, preview: str | None) -> None:
        statement = (
            update(threads)
            .where(
                *self._owned(context),
                threads.c.thread_id == context.thread_id,
            )
            .values(last_message_preview=preview, updated_at=func.now())
        )
        async with self.engine.begin() as connection:
            await connection.execute(statement)
