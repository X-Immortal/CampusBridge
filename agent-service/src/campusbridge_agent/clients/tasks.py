from campusbridge_agent.clients.business_api import BusinessApi
from campusbridge_agent.clients.generated.api.tasks import get_task_detail
from campusbridge_agent.clients.generated.models.task_detail_view import TaskDetailView
from campusbridge_agent.runtime import AgentRuntimeContext


async def load_task(
    business: BusinessApi, context: AgentRuntimeContext, task_id: int
) -> TaskDetailView:
    return await business.read_record(
        context, get_task_detail.asyncio_detailed(client=business.client, task_id=task_id)
    )
