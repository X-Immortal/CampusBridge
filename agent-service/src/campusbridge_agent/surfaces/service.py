"""A2UI surfaces belonging to an authenticated conversation."""

from typing import Annotated
from uuid import uuid4

from pydantic import StringConstraints
from sqlalchemy import or_, select, update
from sqlalchemy.dialects.postgresql import insert
from sqlalchemy.ext.asyncio import AsyncEngine

from campusbridge_agent.database.schema import surfaces
from campusbridge_agent.errors import AgentError, AgentErrorCode
from campusbridge_agent.schemas import ApiModel, JsonObject
from campusbridge_agent.ui.operations import (
    Operation,
    Operations,
    Presentation,
    commit_surface,
    surface_operations,
)


class SurfaceSnapshot(ApiModel):
    surface_id: str
    operations: list[Operation]

    def snapshot(self) -> list[JsonObject]:
        return Operations.dump_python(
            self.operations, mode="json", by_alias=True, exclude_unset=True
        )


CanvasTitle = Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=80)]
CanvasSummary = Annotated[
    str, StringConstraints(strip_whitespace=True, min_length=1, max_length=240)
]


class CanvasInfo(ApiModel):
    surface_id: str
    title: CanvasTitle
    summary: CanvasSummary
    revision: int
    open: bool


class Canvas(SurfaceSnapshot, CanvasInfo):
    pass


class SurfaceService:
    """Both API and tools receive the thread ID from the verified session."""

    def __init__(self, engine: AsyncEngine) -> None:
        self.engine = engine

    async def for_page(
        self, thread_id: str, references: set[str]
    ) -> tuple[list[Canvas], list[SurfaceSnapshot]]:
        statement = (
            select(surfaces)
            .where(
                surfaces.c.thread_id == thread_id,
                or_(surfaces.c.presentation == "canvas", surfaces.c.surface_id.in_(references)),
            )
            .order_by(surfaces.c.surface_id)
        )
        canvases: list[Canvas] = []
        inline: list[SurfaceSnapshot] = []
        async with self.engine.connect() as connection:
            for row in (await connection.execute(statement)).mappings():
                if row["presentation"] == "canvas":
                    canvases.append(Canvas.model_validate(row))
                else:
                    inline.append(SurfaceSnapshot.model_validate(row))
        return canvases, inline

    async def _create(
        self,
        thread_id: str,
        surface_id: str,
        presentation: Presentation,
        components: list[JsonObject],
        data_model: JsonObject,
        *,
        title: str | None = None,
        summary: str | None = None,
    ) -> SurfaceSnapshot | None:
        operations = surface_operations(
            surface_id, components, data_model, presentation=presentation
        )
        canvas = presentation == "canvas"
        statement = (
            insert(surfaces)
            .values(
                thread_id=thread_id,
                surface_id=surface_id,
                presentation=presentation,
                title=title,
                summary=summary,
                operations=commit_surface(surface_id, operations),
                revision=1 if canvas else None,
                open=True if canvas else None,
            )
            .on_conflict_do_nothing()
            .returning(surfaces)
        )
        async with self.engine.begin() as connection:
            row = (await connection.execute(statement)).mappings().one_or_none()
            if row is None:
                return None
            return Canvas.model_validate(row) if canvas else SurfaceSnapshot.model_validate(row)

    async def create_inline(
        self, thread_id: str, surface_id: str, components: list[JsonObject], data_model: JsonObject
    ) -> SurfaceSnapshot:
        while True:
            snapshot = await self._create(thread_id, surface_id, "inline", components, data_model)
            if snapshot:
                return snapshot
            surface_id = f"inline_{uuid4().hex}"

    async def list_canvases(self, thread_id: str) -> list[CanvasInfo]:
        columns = surfaces.c
        statement = (
            select(
                columns.surface_id, columns.title, columns.summary, columns.revision, columns.open
            )
            .where(columns.thread_id == thread_id, columns.presentation == "canvas")
            .order_by(columns.surface_id)
        )
        async with self.engine.connect() as connection:
            rows = (await connection.execute(statement)).mappings()
            return [CanvasInfo.model_validate(row) for row in rows]

    async def get_canvas(self, thread_id: str, surface_id: str) -> Canvas:
        statement = select(surfaces).where(
            surfaces.c.thread_id == thread_id,
            surfaces.c.presentation == "canvas",
            surfaces.c.surface_id == surface_id,
        )
        async with self.engine.connect() as connection:
            row = (await connection.execute(statement)).mappings().one_or_none()
        if row is None:
            raise AgentError(AgentErrorCode.RESOURCE_NOT_FOUND, "Canvas 不存在")
        return Canvas.model_validate(row)

    async def open_canvas(
        self,
        thread_id: str,
        surface_id: str,
        components: list[JsonObject] | None,
        data_model: JsonObject | None,
        *,
        title: str | None,
        summary: str | None,
    ) -> Canvas:
        if components is None:
            if data_model is not None or title is not None or summary is not None:
                raise AgentError(
                    AgentErrorCode.VALIDATION_FAILED, "新建 Canvas 需要组件，重开时只传 surface_id"
                )
            current = await self.get_canvas(thread_id, surface_id)
            if current.open:
                return current
            return await self._save(thread_id, current, open=True)

        if not title or not summary:
            raise AgentError(
                AgentErrorCode.VALIDATION_FAILED, "新建 Canvas 必须提供标题 title 和摘要 summary"
            )
        created = await self._create(
            thread_id,
            surface_id,
            "canvas",
            components,
            data_model or {},
            title=title,
            summary=summary,
        )
        if created is None:
            raise AgentError(
                AgentErrorCode.BUSINESS_CONFLICT,
                "界面编号已使用。重新打开已有 Canvas 时只传 surface_id。",
            )
        assert isinstance(created, Canvas)
        return created

    async def update_canvas(
        self,
        thread_id: str,
        surface_id: str,
        revision: int,
        *,
        operations: list[JsonObject] | None = None,
        open: bool | None = None,
        title: str | None = None,
        summary: str | None = None,
    ) -> Canvas:
        current = await self.get_canvas(thread_id, surface_id)
        if revision != current.revision:
            raise revision_conflict()
        return await self._save(
            thread_id, current, operations=operations, open=open, title=title, summary=summary
        )

    async def _save(
        self,
        thread_id: str,
        current: Canvas,
        *,
        operations: list[JsonObject] | None = None,
        open: bool | None = None,
        title: str | None = None,
        summary: str | None = None,
    ) -> Canvas:
        statement = (
            update(surfaces)
            .where(
                surfaces.c.thread_id == thread_id,
                surfaces.c.presentation == "canvas",
                surfaces.c.surface_id == current.surface_id,
                surfaces.c.revision == current.revision,
            )
            .values(revision=current.revision + 1)
            .returning(surfaces)
        )
        if operations:
            snapshot = commit_surface(current.surface_id, operations, previous=current.snapshot())
            statement = statement.values(operations=snapshot)
        if title is not None:
            statement = statement.values(title=title)
        if summary is not None:
            statement = statement.values(summary=summary)
        if open is not None:
            statement = statement.values(open=open)
        async with self.engine.begin() as connection:
            row = (await connection.execute(statement)).mappings().one_or_none()
        if row is None:
            raise revision_conflict()
        return Canvas.model_validate(row)


def revision_conflict() -> AgentError:
    return AgentError(AgentErrorCode.BUSINESS_CONFLICT, "Canvas 修订号冲突，请读取最新内容")
