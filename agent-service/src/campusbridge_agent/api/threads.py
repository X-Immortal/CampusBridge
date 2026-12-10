from typing import Annotated

from fastapi import APIRouter, Query, Request
from pydantic import BaseModel, ConfigDict, Field

from campusbridge_agent.api.dependencies import OwnedThread, Runtime
from campusbridge_agent.api.responses import ApiError, reply

router = APIRouter(prefix="/threads", tags=["threads"])


class CreateThread(BaseModel):
    model_config = ConfigDict(extra="forbid")
    title: str | None = Field(default=None, min_length=1, max_length=120)


@router.post("")
async def create_thread(request: Request, context: Runtime, body: CreateThread | None = None):
    return reply(
        request, await request.app.state.threads.create(context, body.title if body else None)
    )


@router.get("")
async def list_threads(
    request: Request,
    context: Runtime,
    page: Annotated[int, Query(ge=1, le=100_000)] = 1,
    size: Annotated[int, Query(ge=1, le=100)] = 20,
):
    return reply(request, await request.app.state.threads.list(context, page, size))


@router.get("/{threadId}")
async def get_thread(request: Request, thread: OwnedThread):
    return reply(request, thread)


@router.delete("/{threadId}")
async def archive_thread(request: Request, context: Runtime):
    if not await request.app.state.threads.archive(context):
        raise ApiError(404, "RESOURCE_NOT_FOUND", "会话不存在")
    return reply(request)
