from typing import Annotated
from uuid import UUID

from fastapi import APIRouter, Query, Request

from campusbridge_agent.api.dependencies import Runtime
from campusbridge_agent.api.responses import ApiError, reply
from campusbridge_agent.memory.long_term import ProfilePatch

router = APIRouter(prefix="/memories", tags=["memories"])


@router.get("")
async def list_memories(
    request: Request,
    context: Runtime,
    page: Annotated[int, Query(ge=1, le=100_000)] = 1,
    size: Annotated[int, Query(ge=1, le=50)] = 20,
):
    return reply(request, await request.app.state.memories.list(context, page, size))


@router.patch("/profile")
async def update_profile(request: Request, context: Runtime, patch: ProfilePatch):
    try:
        profile = await request.app.state.memories.update_profile(context, patch)
    except ValueError as exc:
        raise ApiError(400, "VALIDATION_FAILED", "画像包含不可长期保存的实时信息或隐私") from exc
    return reply(request, profile)


@router.delete("/{memoryId}")
async def delete_memory(request: Request, context: Runtime, memoryId: UUID):
    if not await request.app.state.memories.delete(context, memoryId):
        raise ApiError(404, "RESOURCE_NOT_FOUND", "记忆不存在")
    return reply(request)
