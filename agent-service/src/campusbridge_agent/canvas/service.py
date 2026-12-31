"""Editable A2UI surfaces belonging to an authenticated conversation."""

from sqlalchemy import select, update
from sqlalchemy.dialects.postgresql import insert
from sqlalchemy.ext.asyncio import AsyncEngine

from campusbridge_agent.database.schema import canvases
from campusbridge_agent.errors import AgentError, AgentErrorCode
from campusbridge_agent.schemas import ApiModel, JsonObject
from campusbridge_agent.ui.operations import (
    Operation,
    Operations,
    commit_surface,
    surface_operations,
)


class Canvas(ApiModel):
    surface_id: str
    revision: int
    open: bool
    operations: list[Operation]

    def snapshot(self) -> list[JsonObject]:
        return Operations.dump_python(
            self.operations, mode="json", by_alias=True, exclude_unset=True
        )


class CanvasService:
    """Both API and tools receive the thread ID from the verified session."""

    def __init__(self, engine: AsyncEngine) -> None:
        self.engine = engine

    async def list_for_thread(self, thread_id: str) -> list[Canvas]:
        statement = (
            select(canvases)
            .where(canvases.c.thread_id == thread_id)
            .order_by(canvases.c.surface_id)
        )
        async with self.engine.connect() as connection:
            rows = (await connection.execute(statement)).mappings()
            return [Canvas.model_validate(row) for row in rows]

    async def surface_ids(self, thread_id: str) -> set[str]:
        statement = select(canvases.c.surface_id).where(canvases.c.thread_id == thread_id)
        async with self.engine.connect() as connection:
            return set((await connection.scalars(statement)).all())

    async def get(self, thread_id: str, surface_id: str) -> Canvas:
        statement = select(canvases).where(
            canvases.c.thread_id == thread_id, canvases.c.surface_id == surface_id
        )
        async with self.engine.connect() as connection:
            row = (await connection.execute(statement)).mappings().one_or_none()
        if row is None:
            raise AgentError(AgentErrorCode.RESOURCE_NOT_FOUND, "Canvas 不存在")
        return Canvas.model_validate(row)

    async def open(
        self,
        thread_id: str,
        surface_id: str,
        components: list[JsonObject] | None,
        data_model: JsonObject | None,
    ) -> Canvas:
        if components is None:
            if data_model is not None:
                raise AgentError(AgentErrorCode.VALIDATION_FAILED, "创建 Canvas 需要提供组件")
            current = await self.get(thread_id, surface_id)
            if current.open:
                return current
            return await self._save(thread_id, current, open=True)

        operations = surface_operations(
            surface_id, components, data_model or {}, presentation="canvas"
        )
        statement = (
            insert(canvases)
            .values(
                thread_id=thread_id,
                surface_id=surface_id,
                operations=commit_surface(surface_id, operations),
            )
            .on_conflict_do_nothing()
            .returning(canvases)
        )
        async with self.engine.begin() as connection:
            row = (await connection.execute(statement)).mappings().one_or_none()
        if row is None:
            raise AgentError(
                AgentErrorCode.BUSINESS_CONFLICT, "Canvas 已存在，重开时只需提供 surface_id"
            )
        return Canvas.model_validate(row)

    async def update(
        self,
        thread_id: str,
        surface_id: str,
        revision: int,
        *,
        operations: list[JsonObject] | None = None,
        open: bool | None = None,
    ) -> Canvas:
        current = await self.get(thread_id, surface_id)
        if revision != current.revision:
            raise revision_conflict()
        return await self._save(thread_id, current, operations=operations, open=open)

    async def _save(
        self,
        thread_id: str,
        current: Canvas,
        *,
        operations: list[JsonObject] | None = None,
        open: bool | None = None,
    ) -> Canvas:
        statement = (
            update(canvases)
            .where(
                canvases.c.thread_id == thread_id,
                canvases.c.surface_id == current.surface_id,
                canvases.c.revision == current.revision,
            )
            .values(revision=current.revision + 1)
            .returning(canvases)
        )
        if operations:
            snapshot = commit_surface(current.surface_id, operations, previous=current.snapshot())
            statement = statement.values(operations=snapshot)
        if open is not None:
            statement = statement.values(open=open)
        async with self.engine.begin() as connection:
            row = (await connection.execute(statement)).mappings().one_or_none()
        if row is None:
            raise revision_conflict()
        return Canvas.model_validate(row)


def revision_conflict() -> AgentError:
    return AgentError(AgentErrorCode.BUSINESS_CONFLICT, "Canvas 修订号冲突，请读取最新内容")
