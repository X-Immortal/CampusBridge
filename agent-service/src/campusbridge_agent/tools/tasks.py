from langchain.tools import tool
from langchain_core.messages import ToolMessage

from campusbridge_agent.clients.business_api import BusinessApi
from campusbridge_agent.clients.drafts import TaskContent
from campusbridge_agent.clients.generated.api.tasks import (
    cancel_task as cancel_task_api,
)
from campusbridge_agent.clients.generated.api.tasks import edit_task as edit_task_api
from campusbridge_agent.clients.generated.api.tasks import list_my_tasks as my_tasks
from campusbridge_agent.clients.generated.api.tasks import (
    list_tasks,
)
from campusbridge_agent.clients.generated.models.edit_task_request import EditTaskRequest
from campusbridge_agent.clients.generated.models.list_my_tasks_category import ListMyTasksCategory
from campusbridge_agent.clients.generated.models.list_my_tasks_role import ListMyTasksRole
from campusbridge_agent.clients.generated.models.list_my_tasks_sort_by import ListMyTasksSortBy
from campusbridge_agent.clients.generated.models.list_my_tasks_status import ListMyTasksStatus
from campusbridge_agent.clients.generated.models.list_tasks_campus import ListTasksCampus
from campusbridge_agent.clients.generated.models.list_tasks_category import ListTasksCategory
from campusbridge_agent.clients.generated.models.list_tasks_reward_type import ListTasksRewardType
from campusbridge_agent.clients.generated.models.list_tasks_sort_by import ListTasksSortBy
from campusbridge_agent.clients.generated.models.task_detail_view_status import TaskDetailViewStatus
from campusbridge_agent.clients.generated.types import UNSET
from campusbridge_agent.clients.tasks import load_task
from campusbridge_agent.clients.views import TaskBrief, TaskDetails, TaskSummary
from campusbridge_agent.schemas import Page, PositiveId, Size
from campusbridge_agent.tools.common import BusinessRuntime, BusinessTool, paged, tool_result


def task_tools(business: BusinessApi) -> list[BusinessTool]:
    @tool
    async def search_open_tasks(
        runtime: BusinessRuntime,
        keyword: str | None = None,
        category: ListTasksCategory | None = None,
        campus: ListTasksCampus | None = None,
        reward_type: ListTasksRewardType | None = None,
        sort_by: ListTasksSortBy = ListTasksSortBy.CREATED_AT_DESC,
        page: Page = 1,
        size: Size = 5,
    ) -> ToolMessage:
        """按关键词、品类、校区和报酬搜索未过招募截止时间的公开任务。"""
        response = await business.call(
            runtime.context,
            list_tasks.asyncio_detailed(
                client=business.client,
                keyword=keyword or UNSET,
                category=category or UNSET,
                campus=campus or UNSET,
                reward_type=reward_type or UNSET,
                sort_by=sort_by,
                page=page,
                size=size,
            ),
        )
        return tool_result(runtime, paged(response, TaskBrief.project, size=size))

    @tool
    async def get_task_detail(task_id: PositiveId, runtime: BusinessRuntime) -> ToolMessage:
        """查看任务需求、发布者和接单者、招募与履约状态。"""
        task = await load_task(business, runtime.context, task_id)
        return tool_result(runtime, TaskDetails.project(task))

    @tool
    async def list_my_tasks(
        runtime: BusinessRuntime,
        role: ListMyTasksRole | None = None,
        status: ListMyTasksStatus | None = None,
        category: ListMyTasksCategory | None = None,
        sort_by: ListMyTasksSortBy | None = None,
        keyword: str | None = None,
        page: Page = 1,
        size: Size = 5,
    ) -> ToolMessage:
        """按发布者或接单者角色、状态、品类和关键词查询本人任务。"""
        result = await business.call(
            runtime.context,
            my_tasks.asyncio_detailed(
                client=business.client,
                role=role or UNSET,
                status=status or UNSET,
                category=category or UNSET,
                sort_by=sort_by or UNSET,
                keyword=keyword or UNSET,
                page=page,
                size=size,
            ),
        )
        return tool_result(runtime, paged(result, TaskSummary.project, size=size))

    @tool
    async def edit_task(
        task_id: PositiveId,
        terms_version: PositiveId,
        fields: TaskContent,
        runtime: BusinessRuntime,
    ) -> ToolMessage:
        """按所见约定版本全量编辑招募中的任务，保留报酬类型和金额。"""
        body = EditTaskRequest.from_dict({**fields.request_fields(), "termsVersion": terms_version})
        result = await business.call(
            runtime.context,
            edit_task_api.asyncio_detailed(client=business.client, task_id=task_id, body=body),
        )
        return tool_result(runtime, TaskBrief.project(result))

    @tool
    async def cancel_task(task_id: PositiveId, runtime: BusinessRuntime) -> ToolMessage:
        """撤回本人待审核的任务或取消招募。"""
        await business.call(
            runtime.context,
            cancel_task_api.asyncio_detailed(client=business.client, task_id=task_id),
            optional=True,
        )
        return tool_result(runtime, {"taskId": task_id, "status": TaskDetailViewStatus.CANCELLED})

    return [
        BusinessTool(search_open_tasks),
        BusinessTool(get_task_detail),
        BusinessTool(list_my_tasks),
        BusinessTool(cancel_task),
        BusinessTool(edit_task, verified_only=True),
    ]
