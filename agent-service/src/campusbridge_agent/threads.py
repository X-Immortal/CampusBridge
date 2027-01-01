import re
from datetime import datetime
from typing import NamedTuple
from uuid import uuid4

from langchain_core.messages import HumanMessage
from sqlalchemy import delete, func, insert, select, update
from sqlalchemy.ext.asyncio import AsyncEngine
from sqlalchemy.sql import ColumnElement

from campusbridge_agent.database.schema import ThreadStatus, pending_inputs, threads
from campusbridge_agent.messages import MessageMetadata
from campusbridge_agent.runtime import AgentRuntimeContext
from campusbridge_agent.schemas import ApiModel, PageResult


class ThreadView(ApiModel):
    thread_id: str
    title: str | None
    status: ThreadStatus
    last_message_preview: str | None
    created_at: datetime
    updated_at: datetime


_thread_index = select(*(threads.c[name] for name in ThreadView.model_fields))


def initial_title(message: HumanMessage) -> str | None:
    meta = MessageMetadata.of(message)
    if meta.control or meta.user_action is not None or meta.question_id:
        return None
    text = re.sub(
        r"\[((?:\\.|[^][\\\n])+)\]\(cb://[^\s)]+\)",
        lambda m: re.sub(r"\\([\\\[\]])", r"\1", m[1]),
        message.text,
    )
    return " ".join(text.split())[:120] or "图片消息"


class PendingInput(NamedTuple):
    id: int
    message: HumanMessage


class Threads:
    def __init__(self, engine: AsyncEngine) -> None:
        self.engine = engine

    def _owned(self, context: AgentRuntimeContext) -> tuple[ColumnElement[bool], ...]:
        return (
            threads.c.user_id == context.user_id,
            threads.c.status == ThreadStatus.ACTIVE,
        )

    async def create(self, context: AgentRuntimeContext, title: str | None) -> ThreadView:
        statement = (
            insert(threads)
            .values(
                thread_id=f"th_{uuid4().hex}",
                user_id=context.user_id,
                title=title,
            )
            .returning(threads)
        )
        async with self.engine.begin() as connection:
            row = (await connection.execute(statement)).mappings().one()
            return ThreadView.model_validate(row)

    async def list_for_account(
        self, context: AgentRuntimeContext, page: int, size: int
    ) -> PageResult[ThreadView]:
        statement = (
            _thread_index.where(*self._owned(context))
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
        statement = _thread_index.where(
            *self._owned(context),
            threads.c.thread_id == context.thread_id,
        )
        async with self.engine.connect() as connection:
            row = (await connection.execute(statement)).mappings().one_or_none()
        return ThreadView.model_validate(row) if row else None

    async def rename(self, context: AgentRuntimeContext, title: str) -> ThreadView | None:
        statement = (
            update(threads)
            .where(*self._owned(context), threads.c.thread_id == context.thread_id)
            .values(title=title)
            .returning(threads)
        )
        async with self.engine.begin() as connection:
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

    async def append(self, thread_id: str, message: HumanMessage) -> None:
        statement = insert(pending_inputs).values(
            thread_id=thread_id, message_id=message.id, message=message.model_dump(mode="json")
        )
        activity = (
            update(threads)
            .where(threads.c.thread_id == thread_id, threads.c.status == ThreadStatus.ACTIVE)
            .values(
                title=func.coalesce(threads.c.title, initial_title(message)), updated_at=func.now()
            )
            .returning(threads.c.thread_id)
        )
        async with self.engine.begin() as connection:
            (await connection.execute(activity)).scalar_one()
            await connection.execute(statement)

    @staticmethod
    def _after(thread_id: str, offset: int) -> ColumnElement[bool]:
        return (pending_inputs.c.thread_id == thread_id) & (pending_inputs.c.id > offset)

    async def has_after(self, thread_id: str, offset: int) -> bool:
        exists = select(pending_inputs.c.id).where(self._after(thread_id, offset)).exists()
        async with self.engine.connect() as connection:
            return (await connection.execute(select(exists))).scalar_one()

    async def queued_replies(self, thread_id: str, offset: int) -> list[str | None]:
        """One optional question ID per queued input, without fetching media at admission."""
        question = pending_inputs.c.message["response_metadata"]["questionId"].as_string()
        async with self.engine.connect() as connection:
            return list(
                await connection.scalars(select(question).where(self._after(thread_id, offset)))
            )

    async def read_after(self, thread_id: str, offset: int) -> list[PendingInput]:
        statement = (
            select(pending_inputs.c.id, pending_inputs.c.message)
            .where(self._after(thread_id, offset))
            .order_by(pending_inputs.c.id)
        )
        async with self.engine.connect() as connection:
            rows = (await connection.execute(statement)).all()
        return [PendingInput(row.id, HumanMessage.model_validate(row.message)) for row in rows]

    async def delete_through(self, thread_id: str, offset: int) -> None:
        statement = delete(pending_inputs).where(
            pending_inputs.c.thread_id == thread_id, pending_inputs.c.id <= offset
        )
        async with self.engine.begin() as connection:
            await connection.execute(statement)

    async def touch(self, context: AgentRuntimeContext) -> None:
        statement = (
            update(threads)
            .where(*self._owned(context), threads.c.thread_id == context.thread_id)
            .values(updated_at=func.now())
            .returning(threads.c.thread_id)
        )
        async with self.engine.begin() as connection:
            (await connection.execute(statement)).scalar_one()
