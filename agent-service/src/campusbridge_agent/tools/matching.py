from typing import Any

from langchain.tools import ToolRuntime, tool
from langchain_core.tools import BaseTool
from langgraph.types import Command

from campusbridge_agent.auth import AgentRuntimeContext
from campusbridge_agent.clients.business_api import BusinessApi, required
from campusbridge_agent.clients.generated.api.task_applications import (
    accept_application,
    create_application,
    list_applications,
    withdraw_application,
)
from campusbridge_agent.clients.generated.api.tasks import accept_direct
from campusbridge_agent.clients.generated.api.tasks import get_task_detail as task_detail_api
from campusbridge_agent.clients.generated.api.tasks import list_my_tasks as my_tasks
from campusbridge_agent.clients.generated.models.create_task_application_request import (
    CreateTaskApplicationRequest,
)
from campusbridge_agent.clients.generated.models.list_my_tasks_category import ListMyTasksCategory
from campusbridge_agent.clients.generated.models.list_my_tasks_role import ListMyTasksRole
from campusbridge_agent.clients.generated.models.list_my_tasks_status import ListMyTasksStatus
from campusbridge_agent.clients.generated.models.task_detail_view import TaskDetailView
from campusbridge_agent.clients.generated.models.task_version_request import TaskVersionRequest
from campusbridge_agent.clients.generated.types import UNSET
from campusbridge_agent.schemas import Page, PositiveId, Size
from campusbridge_agent.tools.common import (
    Preflight,
    PreparedWrite,
    clipped,
    confirm,
    paged,
    project,
    tool_result,
)
from campusbridge_agent.tools.overview import candidate_profile
from campusbridge_agent.tools.tasks import CARD_FIELDS

TASK_FIELDS = (
    *CARD_FIELDS,
    "deliveryLocation",
    "description",
    "completionStandard",
    "requiresProof",
    "requesterId",
    "requesterName",
    "providerId",
    "providerName",
    "termsVersion",
)
APPLICATION_FIELDS = (
    "id",
    "applicationId",
    "applicantId",
    "taskId",
    "message",
    "status",
    "createdAt",
)


def task_projection(task: TaskDetailView) -> dict[str, Any]:
    return {**project(task, *TASK_FIELDS), "routeHintAvailable": bool(task.route_hint)}


def matching_tools(business: BusinessApi) -> tuple[list[BaseTool], dict[str, Preflight]]:
    call = business.call

    async def lookup(context: AgentRuntimeContext, task_id: int) -> TaskDetailView:
        return await call(task_detail_api.asyncio_detailed, context, task_id=task_id)

    def confirm_terms(title: str, risk: str) -> Preflight:
        async def prepare(context: AgentRuntimeContext, state: dict, args: dict) -> PreparedWrite:
            task = await lookup(context, args["task_id"])
            return PreparedWrite.from_args(
                title,
                {
                    **args,
                    "terms_version": required(task.terms_version),
                    "title": required(task.title),
                },
                risk,
            )

        return prepare

    @tool
    async def get_task_detail(
        task_id: PositiveId, runtime: ToolRuntime[AgentRuntimeContext]
    ) -> dict[str, Any]:
        """查看任务需求、发布者和接单者、招募与履约状态。"""
        task = await lookup(runtime.context, task_id)
        data = task_projection(task)
        for user_id, role in (
            (task.requester_id, "requesterProfile"),
            (task.provider_id, "providerProfile"),
        ):
            if user_id:
                data[role] = await candidate_profile(business, runtime.context, user_id)
        return data

    @tool
    async def list_my_tasks(
        runtime: ToolRuntime[AgentRuntimeContext],
        role: ListMyTasksRole | None = None,
        status: ListMyTasksStatus | None = None,
        category: ListMyTasksCategory | None = None,
        keyword: str | None = None,
        page: Page = 1,
        size: Size = 10,
    ) -> dict[str, Any]:
        """按发布者或接单者角色、状态、品类和关键词查询本人任务。"""
        result = await call(
            my_tasks.asyncio_detailed,
            runtime.context,
            role=role or UNSET,
            status=status or UNSET,
            category=category or UNSET,
            keyword=keyword or UNSET,
            page=page,
            size=size,
        )
        return paged(result, lambda row: project(row, *TASK_FIELDS), size=size)

    @tool
    async def accept_task_directly(
        task_id: PositiveId, runtime: ToolRuntime[AgentRuntimeContext]
    ) -> Command:
        """在审批后承接未过期、先到先得的任务。"""
        result = await call(
            accept_direct.asyncio_detailed,
            runtime.context,
            task_id=task_id,
            body=TaskVersionRequest(
                terms_version=runtime.state["pending_approval"]["locked_params"]["termsVersion"]
            ),
        )
        return tool_result(
            runtime, project(result, "id", "taskId", "status", "acceptedAt", "title")
        )

    @tool
    async def submit_task_application(
        task_id: PositiveId, message: str, runtime: ToolRuntime[AgentRuntimeContext]
    ) -> Command:
        """在审批后向申请挑人的任务提交一条接单申请。"""
        result = await call(
            create_application.asyncio_detailed,
            runtime.context,
            task_id=task_id,
            body=CreateTaskApplicationRequest(
                message=message,
                terms_version=runtime.state["pending_approval"]["locked_params"]["termsVersion"],
            ),
        )
        return tool_result(runtime, project(result, *APPLICATION_FIELDS))

    @tool
    async def withdraw_task_application(
        application_id: PositiveId, runtime: ToolRuntime[AgentRuntimeContext]
    ) -> Command:
        """在审批后撤回本人尚未处理的接单申请。"""
        result = await call(
            withdraw_application.asyncio_detailed, runtime.context, application_id=application_id
        )
        return tool_result(runtime, project(result, *APPLICATION_FIELDS))

    @tool
    async def list_task_applications(
        task_id: PositiveId,
        runtime: ToolRuntime[AgentRuntimeContext],
        page: Page = 1,
        size: Size = 10,
    ) -> dict[str, Any]:
        """由任务发布者查询申请及候选人的公开评价、完成数与留言。"""
        context = runtime.context
        candidates = await call(list_applications.asyncio_detailed, context, task_id=task_id)
        start = (page - 1) * size
        selected = candidates[start : start + size]
        return clipped(
            {
                "taskId": task_id,
                "items": [
                    project(
                        item,
                        *APPLICATION_FIELDS,
                        "nickname",
                        "campus",
                        "avatarUrl",
                        "verified",
                        "completedCount",
                        "positiveRate",
                        "reviewCount",
                    )
                    for item in selected
                ],
                "total": len(candidates),
                "hasMore": start + size < len(candidates),
                "page": page,
                "size": size,
            }
        )

    @tool
    async def select_task_applicant(
        task_id: PositiveId, application_id: PositiveId, runtime: ToolRuntime[AgentRuntimeContext]
    ) -> Command:
        """在审批后选定目标待处理申请并开始履约。"""
        result = await call(
            accept_application.asyncio_detailed,
            runtime.context,
            task_id=task_id,
            application_id=application_id,
            body=TaskVersionRequest(
                terms_version=runtime.state["pending_approval"]["locked_params"]["termsVersion"]
            ),
        )
        return tool_result(runtime, project(result, *APPLICATION_FIELDS))

    return [
        get_task_detail,
        list_my_tasks,
        accept_task_directly,
        submit_task_application,
        withdraw_task_application,
        list_task_applications,
        select_task_applicant,
    ], {
        "accept_task_directly": confirm_terms("直接接单", "接单后进入履约。"),
        "submit_task_application": confirm_terms("提交接单申请", "发布者会收到申请留言。"),
        "withdraw_task_application": confirm("撤回接单申请", "撤回后发布者无法选定该申请。"),
        "select_task_applicant": confirm_terms(
            "选定任务申请者", "选定后进入履约，其余待处理申请自动拒绝。"
        ),
    }
