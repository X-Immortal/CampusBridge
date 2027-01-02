from typing import Annotated, Self

from fastapi import APIRouter, Path, Request
from pydantic import StrictBool, model_validator

from campusbridge_agent.api.dependencies import LockedThread, OwnedThread, Services
from campusbridge_agent.api.responses import ApiResponse, error_responses, reply
from campusbridge_agent.schemas import ApiInput, JsonObject, PositiveVersion, ResourceId
from campusbridge_agent.surfaces.service import Canvas, CanvasInfo
from campusbridge_agent.ui.operations import patch_operation

router = APIRouter(prefix="/threads/{threadId}/canvases", tags=["canvases"])
SurfaceId = Annotated[ResourceId, Path(alias="surfaceId")]


class CanvasChange(ApiInput):
    revision: PositiveVersion
    data: JsonObject | None = None
    open: StrictBool | None = None

    @model_validator(mode="after")
    def check_change(self) -> Self:
        if self.data is None and self.open is None:
            raise ValueError("请提供编辑内容或打开状态")
        return self


@router.get("/{surfaceId}", response_model_exclude_unset=True)
async def get_canvas(
    request: Request, services: Services, thread: OwnedThread, surface_id: SurfaceId
) -> ApiResponse[Canvas]:
    return reply(request, await services.surfaces.get_canvas(thread.thread_id, surface_id))


@router.patch("/{surfaceId}", responses=error_responses(409), response_model_exclude_unset=True)
async def save_canvas(
    request: Request,
    services: Services,
    thread: LockedThread,
    surface_id: SurfaceId,
    body: CanvasChange,
) -> ApiResponse[Canvas | CanvasInfo]:
    await services.runs.require_idle(thread.thread_id)
    if body.open is False and body.data is None:
        return reply(
            request,
            await services.surfaces.close_canvas(thread.thread_id, surface_id, body.revision),
        )
    operations = [patch_operation(surface_id, "", body.data)] if body.data is not None else None
    canvas = await services.surfaces.update_canvas(
        thread.thread_id, surface_id, body.revision, operations=operations, open=body.open
    )
    if body.open:
        return reply(request, canvas)
    return reply(request, CanvasInfo.model_validate(dict(canvas)))
