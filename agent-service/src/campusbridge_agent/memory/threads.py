from collections.abc import AsyncIterator
from contextlib import asynccontextmanager
from datetime import datetime
from uuid import uuid4

from langchain_core.messages import HumanMessage
from pydantic import Field
from sqlalchemy import func, insert, select, update
from sqlalchemy.ext.asyncio import AsyncEngine
from sqlalchemy.sql import ColumnElement

from campusbridge_agent.memory.schema import ThreadStatus, threads
from campusbridge_agent.runtime import AgentRuntimeContext
from campusbridge_agent.schemas import ApiModel, PageResult


class ThreadView(ApiModel):
    thread_id: str
    title: str | None
    active_draft_id: int | None
    pending_inputs: list[HumanMessage] = Field(default_factory=list, exclude=True)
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

    @asynccontextmanager
    async def create(
        self, context: AgentRuntimeContext, title: str | None, draft_id: int | None = None
    ) -> AsyncIterator[ThreadView]:
        """Commit the directory entry only after its initial checkpoint is ready."""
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
            yield ThreadView.model_validate(row)

    async def list(
        self, context: AgentRuntimeContext, page: int, size: int
    ) -> PageResult[ThreadView]:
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
        return PageResult[ThreadView](
            items=[ThreadView.model_validate(row) for row in rows[:size]],
            page=page,
            size=size,
            has_more=len(rows) > size,
        )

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

    async def append_input(self, context: AgentRuntimeContext, message: HumanMessage) -> None:
        statement = (
            update(threads)
            .where(*self._owned(context), threads.c.thread_id == context.thread_id)
            .values(
                pending_inputs=threads.c.pending_inputs.concat([message.model_dump(mode="json")])
            )
            .returning(threads.c.thread_id)
        )
        async with self.engine.begin() as connection:
            (await connection.execute(statement)).scalar_one()

    async def touch(
        self, context: AgentRuntimeContext, preview: str | None, active_draft_id: int | None
    ) -> None:
        statement = (
            update(threads)
            .where(
                *self._owned(context),
                threads.c.thread_id == context.thread_id,
            )
            .values(
                active_draft_id=active_draft_id,
                updated_at=func.now(),
                pending_inputs=[m.model_dump(mode="json") for m in context.run.inbox],
            )
            .returning(threads.c.thread_id)
        )
        if preview is not None:
            statement = statement.values(last_message_preview=preview)
        async with self.engine.begin() as connection:
            (await connection.execute(statement)).scalar_one()
