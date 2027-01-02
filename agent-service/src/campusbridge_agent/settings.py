import asyncio
from collections.abc import Callable
from contextlib import nullcontext
from datetime import datetime
from typing import NamedTuple
from uuid import UUID
from weakref import WeakValueDictionary

from sqlalchemy import case, func, select
from sqlalchemy.dialects.postgresql import insert
from sqlalchemy.ext.asyncio import AsyncEngine

from campusbridge_agent.database.schema import account_settings
from campusbridge_agent.schemas import AssistantSettings


class MemorySettings(NamedTuple):
    enabled: bool = True
    since: datetime | None = None


class AccountSettings:
    def __init__(self, engine: AsyncEngine) -> None:
        self.engine = engine
        self.on_memory_disabled: Callable[[UUID], None] | None = None
        self._locks: WeakValueDictionary[UUID, asyncio.Lock] = WeakValueDictionary()

    def memory_lock(self, user_id: UUID) -> asyncio.Lock:
        """Serialize a user's Mem0 writes with clear and switch changes."""
        return self._locks.setdefault(user_id, asyncio.Lock())

    async def get(self, user_id: UUID) -> AssistantSettings:
        query = select(account_settings).where(account_settings.c.user_id == user_id)
        async with self.engine.connect() as connection:
            row = (await connection.execute(query)).one_or_none()
        return (
            AssistantSettings.model_validate(row, from_attributes=True)
            if row
            else AssistantSettings()
        )

    async def memory(self, user_id: UUID) -> MemorySettings:
        c = account_settings.c
        query = select(c.memory_enabled, c.memory_since).where(c.user_id == user_id)
        async with self.engine.connect() as connection:
            row = (await connection.execute(query)).one_or_none()
        return MemorySettings(*row) if row else MemorySettings()

    async def update(self, user_id: UUID, patch: AssistantSettings) -> AssistantSettings:
        fields = patch.model_dump(exclude_unset=True)
        if not fields:
            return await self.get(user_id)
        changes = fields.copy()
        if fields.get("memory_enabled"):
            c = account_settings.c
            changes["memory_since"] = case(
                (c.memory_enabled.is_(False), func.now()), else_=c.memory_since
            )
        statement = (
            insert(account_settings)
            .values(user_id=user_id, **fields)
            .on_conflict_do_update(index_elements=[account_settings.c.user_id], set_=changes)
            .returning(account_settings)
        )
        lock = self.memory_lock(user_id) if "memory_enabled" in fields else nullcontext()
        async with lock, self.engine.begin() as connection:
            row = (await connection.execute(statement)).one()
        if fields.get("memory_enabled") is False and self.on_memory_disabled:
            self.on_memory_disabled(user_id)
        return AssistantSettings.model_validate(row, from_attributes=True)

    async def mark_memory_cleared(self, user_id: UUID) -> None:
        statement = (
            insert(account_settings)
            .values(user_id=user_id, memory_since=func.now())
            .on_conflict_do_update(
                index_elements=[account_settings.c.user_id], set_={"memory_since": func.now()}
            )
        )
        async with self.engine.begin() as connection:
            await connection.execute(statement)
