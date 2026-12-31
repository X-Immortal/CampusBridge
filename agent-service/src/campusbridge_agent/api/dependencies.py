from collections.abc import AsyncGenerator
from dataclasses import dataclass, replace
from typing import Annotated

import jwt
from fastapi import Depends, Path, Request
from fastapi.security import HTTPAuthorizationCredentials, HTTPBearer

from campusbridge_agent.auth import authenticate
from campusbridge_agent.canvas.service import CanvasService
from campusbridge_agent.clients.business_api import BusinessApi
from campusbridge_agent.config import Settings
from campusbridge_agent.database import Database
from campusbridge_agent.errors import AgentErrorCode, ApiError
from campusbridge_agent.harness.runs import ThreadRuns
from campusbridge_agent.memory.extraction import MemoryExtraction
from campusbridge_agent.memory.long_term import MemoryService
from campusbridge_agent.models.registry import ModelRegistry
from campusbridge_agent.observability.tracing import Tracing
from campusbridge_agent.runtime import AgentGraph, AgentRuntimeContext
from campusbridge_agent.settings import AccountSettings
from campusbridge_agent.threads import Threads, ThreadView


@dataclass(frozen=True, slots=True)
class AppServices:
    settings: Settings
    models: ModelRegistry
    database: Database
    accounts: AccountSettings
    threads: Threads
    canvases: CanvasService
    business: BusinessApi
    business_tools: frozenset[str]
    memories: MemoryService
    extraction: MemoryExtraction
    tracing: Tracing
    graph: AgentGraph
    runs: ThreadRuns


def app_services(request: Request) -> AppServices:
    return request.app.state.services


Services = Annotated[AppServices, Depends(app_services)]


def runtime_context(
    request: Request,
    services: Services,
    credentials: Annotated[
        HTTPAuthorizationCredentials | None,
        Depends(HTTPBearer(bearerFormat="JWT", auto_error=False)),
    ],
) -> AgentRuntimeContext:
    try:
        return authenticate(
            credentials.credentials if credentials else None,
            services.settings.jwt_secret.get_secret_value(),
            request.state.trace_id,
        )
    except jwt.InvalidTokenError as exc:
        raise ApiError(AgentErrorCode.AUTHENTICATION_REQUIRED, "请登录或刷新访问令牌") from exc


Runtime = Annotated[AgentRuntimeContext, Depends(runtime_context)]


def thread_runtime(
    context: Runtime, thread_id: Annotated[str, Path(alias="threadId")]
) -> AgentRuntimeContext:
    return replace(context, thread_id=thread_id)


ThreadRuntime = Annotated[AgentRuntimeContext, Depends(thread_runtime)]


async def owned_thread(services: Services, context: ThreadRuntime) -> ThreadView:
    thread = await services.threads.get(context)
    if thread is None:
        raise ApiError(AgentErrorCode.RESOURCE_NOT_FOUND, "会话不存在")
    return thread


OwnedThread = Annotated[ThreadView, Depends(owned_thread)]


async def locked_thread(services: Services, context: ThreadRuntime) -> AsyncGenerator[ThreadView]:
    assert context.thread_id
    async with services.runs.lock(context.thread_id):
        yield await owned_thread(services, context)


# Release before Starlette starts streaming the response.
LockedThread = Annotated[ThreadView, Depends(locked_thread, scope="function")]
