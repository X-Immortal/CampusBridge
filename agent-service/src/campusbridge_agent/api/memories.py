from fastapi import APIRouter, Request

from campusbridge_agent.api.dependencies import Runtime, Services
from campusbridge_agent.api.responses import ApiResponse, reply

router = APIRouter(prefix="/memories", tags=["memories"])


@router.delete("")
async def clear_memories(
    request: Request, services: Services, context: Runtime
) -> ApiResponse[None]:
    await services.memories.clear(context.user_id)
    services.extraction.discard(context.user_id)
    return reply(request, None)
