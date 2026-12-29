from typing import Annotated

from langchain.tools import tool
from langchain_core.messages import ToolMessage
from pydantic import Field

from campusbridge_agent.clients.business_api import BusinessApi, required
from campusbridge_agent.clients.generated.api.task_applications import (
    accept_application,
    create_application,
    list_applications,
    page_my_applications,
    withdraw_application,
)
from campusbridge_agent.clients.generated.api.tasks import accept_direct
from campusbridge_agent.clients.generated.models.create_task_application_request import (
    CreateTaskApplicationRequest,
)
from campusbridge_agent.clients.generated.models.page_my_applications_sort_by import (
    PageMyApplicationsSortBy,
)
from campusbridge_agent.clients.generated.models.page_my_applications_status import (
    PageMyApplicationsStatus,
)
from campusbridge_agent.clients.generated.models.task_application_view import TaskApplicationView
from campusbridge_agent.clients.generated.models.task_version_request import TaskVersionRequest
from campusbridge_agent.clients.generated.types import UNSET
from campusbridge_agent.clients.views import Applicant, TaskBrief
from campusbridge_agent.schemas import Page, PositiveId, Size
from campusbridge_agent.tools.common import (
    BusinessRuntime,
    BusinessTool,
    ToolData,
    json_fields,
    paged,
    task_page,
    tool_result,
)


def application_view(application: TaskApplicationView) -> ToolData:
    return json_fields(
        id=application.id,
        applicant_id=application.applicant_id,
        task_id=application.task_id,
        message=application.message,
        terms_version=application.terms_version,
        handled_at=application.handled_at,
        status=application.status,
        created_at=application.created_at,
    )


def matching_tools(business: BusinessApi) -> list[BusinessTool]:
    call = business.call

    @tool
    async def list_my_applications(
        runtime: BusinessRuntime,
        status: PageMyApplicationsStatus | None = None,
        task_id: PositiveId | None = None,
        keyword: str | None = None,
        sort_by: PageMyApplicationsSortBy | None = None,
        page: Page = 1,
        size: Size = 5,
    ) -> ToolMessage:
        """分页查看本人申请记录、留言及当前结果，撤回前定位申请编号。"""
        result = await call(
            runtime.context,
            page_my_applications.asyncio_detailed(
                client=business.client,
                status=status or UNSET,
                task_id=task_id or UNSET,
                keyword=keyword or UNSET,
                sort_by=sort_by or UNSET,
                page=page,
                size=size,
            ),
        )
        return tool_result(
            runtime,
            paged(
                result,
                lambda row: {
                    "application": application_view(required(row.application)),
                    "task": TaskBrief.project(required(row.task)),
                },
                size=size,
            ),
        )

    @tool
    async def accept_task_directly(
        task_id: PositiveId, terms_version: PositiveId, runtime: BusinessRuntime
    ) -> ToolMessage:
        """承接未过期、先到先得的任务。"""
        result = await call(
            runtime.context,
            accept_direct.asyncio_detailed(
                client=business.client,
                task_id=task_id,
                body=TaskVersionRequest(terms_version=terms_version),
            ),
        )
        return tool_result(
            runtime,
            json_fields(
                id=result.id,
                task_id=task_id,
                status=result.status,
                accepted_at=result.accepted_at,
                title=result.title,
            ),
        )

    @tool
    async def submit_task_application(
        task_id: PositiveId,
        terms_version: PositiveId,
        message: Annotated[str, Field(min_length=1, max_length=300, pattern=r"\S")],
        runtime: BusinessRuntime,
    ) -> ToolMessage:
        """向申请挑人的任务提交一条接单申请。"""
        result = await call(
            runtime.context,
            create_application.asyncio_detailed(
                client=business.client,
                task_id=task_id,
                body=CreateTaskApplicationRequest(
                    message=message,
                    terms_version=terms_version,
                ),
            ),
        )
        return tool_result(runtime, application_view(result))

    @tool
    async def withdraw_task_application(
        application_id: PositiveId, runtime: BusinessRuntime
    ) -> ToolMessage:
        """撤回本人尚未处理的接单申请。"""
        result = await call(
            runtime.context,
            withdraw_application.asyncio_detailed(
                client=business.client, application_id=application_id
            ),
        )
        return tool_result(runtime, application_view(result))

    @tool
    async def list_task_applications(
        task_id: PositiveId,
        runtime: BusinessRuntime,
        page: Page = 1,
        size: Size = 5,
    ) -> ToolMessage:
        """由任务发布者查询申请及候选人的公开评价、完成数与留言。"""
        context = runtime.context
        candidates = await call(
            context, list_applications.asyncio_detailed(client=business.client, task_id=task_id)
        )
        return tool_result(runtime, task_page(task_id, candidates, page, size, Applicant.project))

    @tool
    async def select_task_applicant(
        task_id: PositiveId,
        application_id: PositiveId,
        terms_version: PositiveId,
        runtime: BusinessRuntime,
    ) -> ToolMessage:
        """选定目标待处理申请并开始履约。"""
        result = await call(
            runtime.context,
            accept_application.asyncio_detailed(
                client=business.client,
                task_id=task_id,
                application_id=application_id,
                body=TaskVersionRequest(terms_version=terms_version),
            ),
        )
        return tool_result(runtime, application_view(result))

    return [
        BusinessTool(list_my_applications),
        BusinessTool(accept_task_directly, verified_only=True),
        BusinessTool(submit_task_application, verified_only=True),
        BusinessTool(withdraw_task_application),
        BusinessTool(list_task_applications),
        BusinessTool(select_task_applicant),
    ]
