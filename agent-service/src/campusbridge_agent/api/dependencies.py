import asyncio
from dataclasses import dataclass, field
from typing import Annotated, Any

import jwt
from fastapi import Depends, Request
from langgraph.graph.state import CompiledStateGraph

from campusbridge_agent.auth import authenticate
from campusbridge_agent.clients.business_api import BusinessApi
from campusbridge_agent.config import Settings
from campusbridge_agent.errors import AgentErrorCode, ApiError
from campusbridge_agent.harness.resume import ApprovalResolver
from campusbridge_agent.memory.database import Database
from campusbridge_agent.memory.long_term import MemoryService
from campusbridge_agent.memory.threads import Threads, ThreadView
from campusbridge_agent.models.registry import ModelRegistry
from campusbridge_agent.observability.tracing import Tracing
from campusbridge_agent.runtime import AgentRuntimeContext


@dataclass(frozen=True, slots=True)
class AppServices:
    settings: Settings
    models: ModelRegistry
    database: Database
    threads: Threads
    business: BusinessApi
    memories: MemoryService
    tracing: Tracing
    graph: CompiledStateGraph[Any, AgentRuntimeContext, Any, Any]
    approvals: ApprovalResolver
    runs: dict[tuple[int, str, str], asyncio.Task[None]] = field(default_factory=dict)
    active_threads: set[tuple[int, str]] = field(default_factory=set)


def app_services(request: Request) -> AppServices:
    return request.app.state.services


Services = Annotated[AppServices, Depends(app_services)]


def runtime_context(request: Request, services: Services) -> AgentRuntimeContext:
    try:
        return authenticate(
            request.headers.get("Authorization", ""),
            services.settings.jwt_secret.get_secret_value(),
            request.state.trace_id,
            request.path_params.get("threadId"),
        )
    except jwt.InvalidTokenError as exc:
        raise ApiError(AgentErrorCode.AUTHENTICATION_REQUIRED, "请登录或刷新访问令牌") from exc


Runtime = Annotated[AgentRuntimeContext, Depends(runtime_context)]


async def owned_thread(services: Services, context: Runtime) -> ThreadView:
    thread = await services.threads.get(context)
    if thread is None:
        raise ApiError(AgentErrorCode.RESOURCE_NOT_FOUND, "会话不存在")
    return thread


OwnedThread = Annotated[ThreadView, Depends(owned_thread)]
