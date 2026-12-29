from typing import Annotated
from uuid import UUID

from fastapi import APIRouter, Path, Query, Request

from campusbridge_agent.api.dependencies import Runtime, Services
from campusbridge_agent.api.responses import ApiResponse, reply
from campusbridge_agent.memory.long_term import MemoryPatch, MemoryView
from campusbridge_agent.schemas import PageResult

MemoryId = Annotated[UUID, Path(alias="memoryId")]

router = APIRouter(prefix="/memories", tags=["memories"])


@router.get("", response_model_exclude_unset=True)
async def list_memories(
    request: Request,
    services: Services,
    context: Runtime,
    page: Annotated[int, Query(ge=1, le=100_000)] = 1,
    size: Annotated[int, Query(ge=1, le=50)] = 20,
) -> ApiResponse[PageResult[MemoryView]]:
    return reply(request, await services.memories.list(context, page, size))


@router.patch("/{memoryId}")
async def update_memory(
    request: Request, services: Services, context: Runtime, memory_id: MemoryId, patch: MemoryPatch
) -> ApiResponse[MemoryView]:
    return reply(request, await services.memories.update(context, memory_id, patch.content))


@router.delete("/{memoryId}")
async def delete_memory(
    request: Request, services: Services, context: Runtime, memory_id: MemoryId
) -> ApiResponse[None]:
    await services.memories.delete(context, memory_id)
    return reply(request, None)
