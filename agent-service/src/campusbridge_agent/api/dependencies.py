from typing import Annotated

import jwt
from fastapi import Depends, Request

from campusbridge_agent.auth import authenticate
from campusbridge_agent.errors import AgentErrorCode, ApiError
from campusbridge_agent.memory.threads import ThreadView
from campusbridge_agent.runtime import AgentRuntimeContext


def runtime_context(request: Request) -> AgentRuntimeContext:
    try:
        return authenticate(
            request.headers.get("Authorization", ""),
            request.app.state.settings.jwt_secret.get_secret_value(),
            request.state.trace_id,
            request.path_params.get("threadId"),
        )
    except jwt.InvalidTokenError as exc:
        raise ApiError(AgentErrorCode.AUTHENTICATION_REQUIRED, "请登录或刷新访问令牌") from exc


Runtime = Annotated[AgentRuntimeContext, Depends(runtime_context)]


async def owned_thread(request: Request, context: Runtime) -> ThreadView:
    thread = await request.app.state.threads.get(context)
    if thread is None:
        raise ApiError(AgentErrorCode.RESOURCE_NOT_FOUND, "会话不存在")
    return thread


OwnedThread = Annotated[ThreadView, Depends(owned_thread)]
