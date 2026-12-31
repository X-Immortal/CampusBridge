from fastapi import APIRouter, Request

from campusbridge_agent.api.dependencies import Runtime, Services
from campusbridge_agent.api.responses import ApiResponse, error_responses, reply
from campusbridge_agent.schemas import AssistantSettings

router = APIRouter(prefix="/settings", tags=["settings"])


@router.get("")
async def get_settings(
    request: Request, services: Services, context: Runtime
) -> ApiResponse[AssistantSettings]:
    return reply(request, await services.accounts.get(context.user_id))


@router.patch("", responses=error_responses(400))
async def update_settings(
    request: Request, services: Services, context: Runtime, patch: AssistantSettings
) -> ApiResponse[AssistantSettings]:
    return reply(request, await services.accounts.update(context.user_id, patch))
