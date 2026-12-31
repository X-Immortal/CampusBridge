import asyncio
from collections.abc import AsyncGenerator
from contextlib import AsyncExitStack, asynccontextmanager
from typing import Literal

import httpx2
from fastapi import APIRouter, FastAPI, Request
from psycopg import Error as PostgresError
from psycopg_pool import PoolTimeout

from campusbridge_agent.api.canvases import router as canvas_router
from campusbridge_agent.api.dependencies import AppServices, Services
from campusbridge_agent.api.memories import router as memory_router
from campusbridge_agent.api.responses import ApiResponse, ErrorResponse, install_responses, reply
from campusbridge_agent.api.runs import router as runs_router
from campusbridge_agent.api.settings import router as settings_router
from campusbridge_agent.api.threads import router as threads_router
from campusbridge_agent.canvas.service import CanvasService
from campusbridge_agent.clients.business_api import BusinessApi
from campusbridge_agent.config import Settings
from campusbridge_agent.database import open_database
from campusbridge_agent.errors import AgentErrorCode, ApiError
from campusbridge_agent.harness.agent import build_agent
from campusbridge_agent.harness.runs import ThreadRuns
from campusbridge_agent.memory.extraction import MemoryExtraction
from campusbridge_agent.memory.long_term import MemoryService
from campusbridge_agent.models.registry import ModelRegistry
from campusbridge_agent.observability.tracing import Tracing
from campusbridge_agent.schemas import ApiModel
from campusbridge_agent.settings import AccountSettings
from campusbridge_agent.skills.catalog import knowledge_backend
from campusbridge_agent.threads import Threads
from campusbridge_agent.tools.registry import ToolRegistry

router = APIRouter(
    prefix="/api/agent/v1",
    responses={"4XX": {"model": ErrorResponse}, "5XX": {"model": ErrorResponse}},
)
router.include_router(threads_router)
router.include_router(canvas_router)
router.include_router(runs_router)
router.include_router(memory_router)
router.include_router(settings_router)


class HealthView(ApiModel):
    status: Literal["UP"] = "UP"
    postgres: bool
    pgvector: bool
    business_service: bool | None


@router.get("/health", tags=["health"])
async def health(request: Request, services: Services) -> ApiResponse[HealthView]:
    try:
        async with services.database.pool.connection(timeout=3) as connection:
            cursor = await connection.execute(
                "SELECT extversion FROM pg_extension WHERE extname='vector'"
            )
            vector = await cursor.fetchone()
    except (PostgresError, PoolTimeout) as exc:
        raise ApiError(AgentErrorCode.SERVICE_UNAVAILABLE, "PostgreSQL 暂不可用") from exc
    if vector is None:
        raise ApiError(AgentErrorCode.SERVICE_UNAVAILABLE, "PostgreSQL 缺少 vector 扩展")
    business_service = None
    if services.settings.business_health_check:
        business_service = await services.business.healthy()
    return reply(
        request,
        HealthView(postgres=True, pgvector=True, business_service=business_service),
    )


def create_app(
    settings: Settings | None = None,
    *,
    models: ModelRegistry | None = None,
    business_transport: httpx2.AsyncBaseTransport | None = None,
) -> FastAPI:
    @asynccontextmanager
    async def lifespan(app: FastAPI) -> AsyncGenerator[None]:
        resolved = settings or Settings.model_validate({})
        skills = knowledge_backend(resolved.skill_path())
        registry = models or ModelRegistry.from_settings(resolved)
        async with AsyncExitStack() as resources:
            database = await resources.enter_async_context(open_database(resolved))
            business = BusinessApi(
                str(resolved.business_api_base_url), transport=business_transport
            )
            resources.push_async_callback(business.close)
            tracing = Tracing(resolved)
            resources.push_async_callback(tracing.close)
            accounts = AccountSettings(database.engine)
            memories = await MemoryService.open(
                resolved, registry.memory_extraction, registry.embedding, accounts
            )
            resources.push_async_callback(memories.close)
            tools = ToolRegistry.build(business)
            canvases = CanvasService(database.engine)
            threads = Threads(database.engine)
            graph = build_agent(
                threads=threads,
                canvases=canvases,
                checkpointer=database.checkpointer,
                models=registry,
                business_tools=tools,
                skills=skills,
                accounts=accounts,
                memories=memories,
            )
            tasks = await resources.enter_async_context(asyncio.TaskGroup())
            extraction = MemoryExtraction(resolved, memories, graph, tasks)
            resources.callback(extraction.stop)
            app.state.services = AppServices(
                settings=resolved,
                models=registry,
                database=database,
                threads=threads,
                canvases=canvases,
                accounts=accounts,
                business=business,
                business_tools=frozenset(tools.tools),
                memories=memories,
                extraction=extraction,
                runs=ThreadRuns(graph, threads, tracing, tasks, extraction.on_finish),
                tracing=tracing,
                graph=graph,
            )
            yield

    app = FastAPI(title="CampusBridge Agent Service", lifespan=lifespan)
    install_responses(app)
    app.include_router(router)
    return app


app = create_app()
