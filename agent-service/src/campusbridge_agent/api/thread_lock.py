from collections.abc import AsyncIterator

from fastapi import Request

from campusbridge_agent.api.dependencies import Runtime
from campusbridge_agent.errors import AgentErrorCode, ApiError


async def exclusive_thread(
    request: Request, context: Runtime, threadId: str
) -> AsyncIterator[None]:
    """Keep mutations exclusive until FastAPI finishes sending the response."""
    active: set[tuple[int, str]] = request.app.state.active_threads
    key = (context.user_id, threadId)
    if key in active:
        raise ApiError(AgentErrorCode.RUN_ALREADY_ACTIVE, "此会话正在处理另一项操作")
    active.add(key)
    try:
        yield
    finally:
        active.discard(key)
