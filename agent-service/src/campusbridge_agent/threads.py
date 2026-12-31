import json
from collections.abc import Sequence
from datetime import datetime
from typing import NamedTuple
from uuid import uuid4

from langchain_core.messages import BaseMessage, HumanMessage, ToolMessage
from sqlalchemy import delete, func, insert, select, update
from sqlalchemy.ext.asyncio import AsyncEngine
from sqlalchemy.sql import ColumnElement

from campusbridge_agent.database.schema import ThreadStatus, pending_inputs, threads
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


def last_user_text(messages: Sequence[BaseMessage]) -> str | None:
    for message in reversed(messages):
        meta = message.response_metadata
        if (
            isinstance(message, HumanMessage)
            and not meta.get("control")
            and "userAction" not in meta
        ):
            text = meta.get("answer", message.text)
        elif isinstance(message, ToolMessage) and meta.get("userReply"):
            text = json.loads(message.text)
        else:
            continue
        if isinstance(text, str):
            return text or "[图片]"
    return None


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
        async with self.engine.begin() as connection:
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

    async def touch(self, context: AgentRuntimeContext, messages: Sequence[BaseMessage]) -> None:
        statement = (
            update(threads)
            .where(*self._owned(context), threads.c.thread_id == context.thread_id)
            .values(updated_at=func.now())
            .returning(threads.c.thread_id)
        )
        if preview := last_user_text(messages):
            statement = statement.values(last_message_preview=preview[:160])
        async with self.engine.begin() as connection:
            (await connection.execute(statement)).scalar_one()
