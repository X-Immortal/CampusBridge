from typing import Annotated
from uuid import UUID

from fastapi import APIRouter, Path, Query, Request

from campusbridge_agent.api.dependencies import Runtime, Services
from campusbridge_agent.api.responses import ApiResponse, reply
from campusbridge_agent.errors import AgentErrorCode, ApiError
from campusbridge_agent.memory.long_term import MemoryPage, ProfilePatch, ProfileView

router = APIRouter(prefix="/memories", tags=["memories"])


@router.get("", response_model_exclude_unset=True)
async def list_memories(
    request: Request,
    services: Services,
    context: Runtime,
    page: Annotated[int, Query(ge=1, le=100_000)] = 1,
    size: Annotated[int, Query(ge=1, le=50)] = 20,
) -> ApiResponse[MemoryPage]:
    return reply(request, await services.memories.list(context, page, size))


@router.patch("/profile", response_model_exclude_unset=True)
async def update_profile(
    request: Request, services: Services, context: Runtime, patch: ProfilePatch
) -> ApiResponse[ProfileView]:
    profile = await services.memories.update_profile(context, patch)
    return reply(request, profile)


@router.delete("/{memoryId}")
async def delete_memory(
    request: Request,
    services: Services,
    context: Runtime,
    memory_id: Annotated[UUID, Path(alias="memoryId")],
) -> ApiResponse[None]:
    if not await services.memories.delete(context, memory_id):
        raise ApiError(AgentErrorCode.RESOURCE_NOT_FOUND, "记忆不存在")
    return reply(request, None)
