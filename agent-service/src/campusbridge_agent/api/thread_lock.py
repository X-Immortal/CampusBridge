from collections.abc import AsyncGenerator

from campusbridge_agent.api.dependencies import Services, ThreadRuntime
from campusbridge_agent.errors import AgentErrorCode, ApiError


async def exclusive_thread(services: Services, context: ThreadRuntime) -> AsyncGenerator[None]:
    """Keep mutations exclusive until FastAPI finishes sending the response."""
    active = services.active_threads
    assert context.thread_id is not None
    key = (context.user_id, context.thread_id)
    if key in active:
        raise ApiError(AgentErrorCode.RUN_ALREADY_ACTIVE, "此会话正在处理另一项操作")
    active.add(key)
    try:
        yield
    finally:
        active.discard(key)
