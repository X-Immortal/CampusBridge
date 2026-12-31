from typing import Annotated, Self

from fastapi import APIRouter, Path, Request
from pydantic import StrictBool, model_validator

from campusbridge_agent.api.dependencies import OwnedThread, Services
from campusbridge_agent.api.responses import ApiResponse, reply
from campusbridge_agent.canvas.service import Canvas
from campusbridge_agent.errors import AgentErrorCode, ApiError
from campusbridge_agent.schemas import ApiInput, Identifier, JsonObject, PositiveId
from campusbridge_agent.ui.operations import patch_operation

router = APIRouter(prefix="/threads/{threadId}/canvases", tags=["canvases"])
SurfaceId = Annotated[Identifier, Path(alias="surfaceId")]


class CanvasChange(ApiInput):
    revision: PositiveId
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
    return reply(request, await services.canvases.get(thread.thread_id, surface_id))


@router.patch("/{surfaceId}", response_model_exclude_unset=True)
async def save_canvas(
    request: Request,
    services: Services,
    thread: OwnedThread,
    surface_id: SurfaceId,
    body: CanvasChange,
) -> ApiResponse[Canvas]:
    if thread.thread_id in services.runs.active:
        raise ApiError(AgentErrorCode.RUN_ALREADY_ACTIVE, "助手运行期间 Canvas 只读")
    operations = [patch_operation(surface_id, "", body.data)] if body.data is not None else None
    canvas = await services.canvases.update(
        thread.thread_id, surface_id, body.revision, operations=operations, open=body.open
    )
    return reply(request, canvas)
