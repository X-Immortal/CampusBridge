import asyncio
from datetime import datetime
from typing import NamedTuple
from weakref import WeakValueDictionary

from sqlalchemy import func, select, update
from sqlalchemy.dialects.postgresql import insert
from sqlalchemy.ext.asyncio import AsyncConnection, AsyncEngine

from campusbridge_agent.memory.schema import account_settings, threads
from campusbridge_agent.schemas import AssistantSettings


class MemorySettings(NamedTuple):
    enabled: bool = True
    revision: int = 0
    since: datetime | None = None


class AccountSettings:
    def __init__(self, engine: AsyncEngine) -> None:
        self.engine = engine
        self._locks: WeakValueDictionary[int, asyncio.Lock] = WeakValueDictionary()

    def memory_lock(self, user_id: int) -> asyncio.Lock:
        """Serialize a user's Mem0 writes with clear and switch changes."""
        return self._locks.setdefault(user_id, asyncio.Lock())

    async def get(self, user_id: int) -> AssistantSettings:
        query = select(account_settings).where(account_settings.c.user_id == user_id)
        async with self.engine.connect() as connection:
            row = (await connection.execute(query)).one_or_none()
        return (
            AssistantSettings.model_validate(row, from_attributes=True)
            if row
            else AssistantSettings()
        )

    async def memory(self, user_id: int) -> MemorySettings:
        c = account_settings.c
        query = select(c.memory_enabled, c.memory_revision, c.memory_since).where(
            c.user_id == user_id
        )
        async with self.engine.connect() as connection:
            row = (await connection.execute(query)).one_or_none()
        return MemorySettings(*row) if row else MemorySettings()

    async def update(self, user_id: int, patch: AssistantSettings) -> AssistantSettings:
        fields = patch.model_dump(exclude_unset=True)
        if not fields:
            return await self.get(user_id)
        statement = (
            insert(account_settings)
            .values(user_id=user_id, **fields)
            .on_conflict_do_update(index_elements=[account_settings.c.user_id], set_=fields)
            .returning(account_settings)
        )
        if "memory_enabled" not in fields:
            async with self.engine.begin() as connection:
                row = (await connection.execute(statement)).one()
        else:
            async with self.memory_lock(user_id):
                changed = (await self.memory(user_id)).enabled != patch.memory_enabled
                async with self.engine.begin() as connection:
                    row = (await connection.execute(statement)).one()
                    if changed:
                        await self._reset(connection, user_id)
        return AssistantSettings.model_validate(row, from_attributes=True)

    async def memory_changed(self, user_id: int, *, clear: bool = False) -> None:
        async with self.engine.begin() as connection:
            if clear:
                await self._reset(connection, user_id)
                return
            await connection.execute(
                insert(account_settings)
                .values(user_id=user_id, memory_revision=1)
                .on_conflict_do_update(
                    index_elements=[account_settings.c.user_id],
                    set_={"memory_revision": account_settings.c.memory_revision + 1},
                )
            )

    async def _reset(self, connection: AsyncConnection, user_id: int) -> None:
        await connection.execute(
            insert(account_settings)
            .values(user_id=user_id, memory_since=func.now())
            .on_conflict_do_update(
                index_elements=[account_settings.c.user_id],
                set_={"memory_since": func.now()},
            )
        )
        await connection.execute(
            update(threads)
            .where(threads.c.user_id == user_id, threads.c.memory_last_at.is_not(None))
            .values(memory_cursor=threads.c.memory_end, memory_turns=0, memory_last_at=None)
        )
