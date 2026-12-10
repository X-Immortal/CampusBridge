from contextlib import asynccontextmanager

import httpx2
from fastapi import APIRouter, FastAPI, Request
from langchain_core.embeddings import Embeddings
from psycopg import Error as PostgresError
from psycopg_pool import PoolTimeout

from campusbridge_agent.api.responses import ApiError, install_responses, reply
from campusbridge_agent.api.threads import router as threads_router
from campusbridge_agent.clients.business_api import BusinessApi
from campusbridge_agent.config import Settings
from campusbridge_agent.memory.database import open_database
from campusbridge_agent.memory.threads import Threads

router = APIRouter(prefix="/api/agent/v1")
router.include_router(threads_router)


@router.get("/health")
async def health(request: Request):
    try:
        async with request.app.state.database.pool.connection(timeout=3) as connection:
            cursor = await connection.execute(
                "SELECT extversion FROM pg_extension WHERE extname='vector'"
            )
            vector = await cursor.fetchone()
    except (PostgresError, PoolTimeout) as exc:
        raise ApiError(503, "SERVICE_UNAVAILABLE", "PostgreSQL 暂不可用") from exc
    if vector is None:
        raise ApiError(503, "SERVICE_UNAVAILABLE", "PostgreSQL 缺少 vector 扩展")
    business_service = None
    if request.app.state.settings.business_health_check:
        business_service = await request.app.state.business.healthy()
    return reply(
        request,
        {"status": "UP", "postgres": True, "pgvector": True, "businessService": business_service},
    )


def create_app(
    settings: Settings | None = None,
    *,
    embeddings: Embeddings | None = None,
    business_transport: httpx2.AsyncBaseTransport | None = None,
) -> FastAPI:
    @asynccontextmanager
    async def lifespan(app: FastAPI):
        resolved = settings or Settings()
        app.state.settings = resolved
        async with open_database(resolved, embeddings) as database:
            business = BusinessApi(
                str(resolved.business_api_base_url), transport=business_transport
            )
            app.state.database = database
            app.state.threads = Threads(database.engine)
            app.state.business = business
            try:
                yield
            finally:
                await business.close()

    app = FastAPI(title="CampusBridge Agent Service", lifespan=lifespan)
    install_responses(app)
    app.include_router(router)
    return app


app = create_app()
