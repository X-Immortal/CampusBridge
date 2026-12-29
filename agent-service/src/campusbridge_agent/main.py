from collections.abc import AsyncIterator
from contextlib import AsyncExitStack, asynccontextmanager
from typing import Literal

import httpx2
from fastapi import APIRouter, FastAPI, Request
from langchain_core.embeddings import Embeddings
from psycopg import Error as PostgresError
from psycopg_pool import PoolTimeout

from campusbridge_agent.api.dependencies import AppServices, Services
from campusbridge_agent.api.memories import router as memory_router
from campusbridge_agent.api.responses import ApiResponse, ErrorResponse, install_responses, reply
from campusbridge_agent.api.runs import router as runs_router
from campusbridge_agent.api.settings import router as settings_router
from campusbridge_agent.api.threads import router as threads_router
from campusbridge_agent.clients.business_api import BusinessApi
from campusbridge_agent.config import Settings
from campusbridge_agent.errors import AgentErrorCode, ApiError
from campusbridge_agent.harness.agent import build_agent
from campusbridge_agent.harness.resume import ApprovalResolver
from campusbridge_agent.memory.database import open_database
from campusbridge_agent.memory.executions import Executions
from campusbridge_agent.memory.long_term import MemoryService
from campusbridge_agent.memory.settings import AccountSettings
from campusbridge_agent.memory.threads import Threads
from campusbridge_agent.models.registry import ModelRegistry
from campusbridge_agent.observability.tracing import Tracing
from campusbridge_agent.schemas import ApiModel
from campusbridge_agent.skills.catalog import knowledge_backend
from campusbridge_agent.tools.registry import ToolRegistry
from campusbridge_agent.ui.questions import ask_user
from campusbridge_agent.ui.tools import open_canvas, show_ui, update_canvas

router = APIRouter(
    prefix="/api/agent/v1",
    responses={"4XX": {"model": ErrorResponse}, "5XX": {"model": ErrorResponse}},
)
router.include_router(threads_router)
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
    embeddings: Embeddings | None = None,
    models: ModelRegistry | None = None,
    business_transport: httpx2.AsyncBaseTransport | None = None,
) -> FastAPI:
    @asynccontextmanager
    async def lifespan(app: FastAPI) -> AsyncIterator[None]:
        resolved = settings or Settings()  # pyright: ignore[reportCallIssue]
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
                resolved, registry.memory_extraction, embeddings or registry.embedding, accounts
            )
            resources.push_async_callback(memories.close)
            executions = Executions(database.engine)
            tools = ToolRegistry.build(business)
            graph = build_agent(
                database,
                registry,
                tools,
                skills,
                [show_ui, open_canvas, update_canvas, ask_user],
                executions,
                memories=memories,
            )
            app.state.services = AppServices(
                settings=resolved,
                models=registry,
                database=database,
                threads=Threads(database.engine),
                accounts=accounts,
                business=business,
                memories=memories,
                tracing=tracing,
                graph=graph,
                approvals=ApprovalResolver(graph, executions, tools),
            )
            yield

    app = FastAPI(title="CampusBridge Agent Service", lifespan=lifespan)
    install_responses(app)
    app.include_router(router)
    return app


app = create_app()
