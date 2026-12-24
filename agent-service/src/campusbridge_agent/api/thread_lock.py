from collections.abc import AsyncIterator

from campusbridge_agent.api.dependencies import Runtime, Services
from campusbridge_agent.errors import AgentErrorCode, ApiError


async def exclusive_thread(
    services: Services, context: Runtime, threadId: str
) -> AsyncIterator[None]:
    """Keep mutations exclusive until FastAPI finishes sending the response."""
    active = services.active_threads
    key = (context.user_id, threadId)
    if key in active:
        raise ApiError(AgentErrorCode.RUN_ALREADY_ACTIVE, "此会话正在处理另一项操作")
    active.add(key)
    try:
        yield
    finally:
        active.discard(key)
