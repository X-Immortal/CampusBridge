from collections.abc import AsyncIterator
from contextlib import asynccontextmanager
from typing import Literal

import httpx2
from fastapi import APIRouter, FastAPI, Request
from langchain_core.embeddings import Embeddings
from psycopg import Error as PostgresError
from psycopg_pool import PoolTimeout

from campusbridge_agent.api.memories import router as memory_router
from campusbridge_agent.api.responses import ApiResponse, ErrorResponse, install_responses, reply
from campusbridge_agent.api.runs import router as runs_router
from campusbridge_agent.api.threads import router as threads_router
from campusbridge_agent.clients.business_api import BusinessApi
from campusbridge_agent.config import Settings
from campusbridge_agent.errors import AgentErrorCode, ApiError
from campusbridge_agent.harness.agent import build_agent
from campusbridge_agent.harness.resume import ApprovalResolver
from campusbridge_agent.memory.database import open_database
from campusbridge_agent.memory.executions import Executions
from campusbridge_agent.memory.long_term import MemoryService
from campusbridge_agent.memory.threads import Threads
from campusbridge_agent.models.registry import ModelRegistry
from campusbridge_agent.observability.tracing import Tracing
from campusbridge_agent.schemas import ApiModel
from campusbridge_agent.skills.catalog import SkillCatalog
from campusbridge_agent.tools.registry import ToolRegistry
from campusbridge_agent.ui.tools import ask_user, show_ui, update_ui

router = APIRouter(
    prefix="/api/agent/v1",
    responses={"4XX": {"model": ErrorResponse}, "5XX": {"model": ErrorResponse}},
)
router.include_router(threads_router)
router.include_router(runs_router)
router.include_router(memory_router)


class HealthView(ApiModel):
    status: Literal["UP"] = "UP"
    postgres: bool
    pgvector: bool
    business_service: bool | None


@router.get("/health", tags=["health"])
async def health(request: Request) -> ApiResponse[HealthView]:
    try:
        async with request.app.state.database.pool.connection(timeout=3) as connection:
            cursor = await connection.execute(
                "SELECT extversion FROM pg_extension WHERE extname='vector'"
            )
            vector = await cursor.fetchone()
    except (PostgresError, PoolTimeout) as exc:
        raise ApiError(AgentErrorCode.SERVICE_UNAVAILABLE, "PostgreSQL 暂不可用") from exc
    if vector is None:
        raise ApiError(AgentErrorCode.SERVICE_UNAVAILABLE, "PostgreSQL 缺少 vector 扩展")
    business_service = None
    if request.app.state.settings.business_health_check:
        business_service = await request.app.state.business.healthy()
    return reply(
        request,
        HealthView(postgres=True, pgvector=True, business_service=business_service),
    )


def create_app(
    settings: Settings | None = None,
    *,
    embeddings: Embeddings | None = None,
    models: ModelRegistry | None = None,
    business_transport: httpx2.AsyncBaseTransport | None = None,
) -> FastAPI:
    @asynccontextmanager
    async def lifespan(app: FastAPI) -> AsyncIterator[None]:
        resolved = settings or Settings()  # pyright: ignore[reportCallIssue]
        skills = SkillCatalog(resolved.skill_path())
        app.state.settings = resolved
        registry = models or ModelRegistry.from_settings(resolved)
        app.state.models = registry
        async with open_database(resolved, embeddings or registry.embedding) as database:
            business = BusinessApi(
                str(resolved.business_api_base_url), transport=business_transport
            )
            app.state.database = database
            app.state.threads = Threads(database.engine)
            app.state.business = business
            tracing = Tracing(resolved)
            memories = MemoryService(
                database.store,
                registry.memory_extraction,
                index=database.index,
                callbacks=tracing.callbacks,
            )
            try:
                app.state.tracing = tracing
                app.state.memories = memories
                executions = Executions(database.engine)
                app.state.executions = executions
                app.state.runs = {}
                app.state.active_threads = set()
                tools = ToolRegistry.build(business)
                app.state.graph = build_agent(
                    database,
                    registry,
                    tools,
                    skills,
                    [show_ui, update_ui, ask_user],
                    executions,
                    memories=memories,
                )
                app.state.approvals = ApprovalResolver(app.state.graph, executions, tools)
                yield
            finally:
                await memories.close()
                await tracing.close()
                await business.close()

    app = FastAPI(title="CampusBridge Agent Service", lifespan=lifespan)
    install_responses(app)
    app.include_router(router)
    return app


app = create_app()
