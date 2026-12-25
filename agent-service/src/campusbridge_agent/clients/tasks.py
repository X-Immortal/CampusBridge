from campusbridge_agent.clients.business_api import BusinessApi, BusinessApiError
from campusbridge_agent.clients.generated.api.tasks import get_task_detail
from campusbridge_agent.clients.generated.models.task_detail_view import TaskDetailView
from campusbridge_agent.errors import AgentErrorCode
from campusbridge_agent.runtime import AgentRuntimeContext


class TaskReadError(BusinessApiError):
    """The task could not be read before submitting a confirmed write."""


async def load_task(
    business: BusinessApi, context: AgentRuntimeContext, task_id: int
) -> TaskDetailView:
    try:
        return await business.call(
            context, get_task_detail.asyncio_detailed(client=business.client, task_id=task_id)
        )
    except BusinessApiError as exc:
        if exc.http_status < 500:
            raise
        raise TaskReadError(AgentErrorCode.SERVICE_UNAVAILABLE, "暂时无法读取任务，请重试") from exc
