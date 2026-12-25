from typing import Annotated

from langchain.tools import tool
from langgraph.types import Command
from pydantic import Field

from campusbridge_agent.clients.business_api import BusinessApi, required
from campusbridge_agent.clients.drafts import editable_fields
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
from campusbridge_agent.clients.generated.models.task_candidate_view import TaskCandidateView
from campusbridge_agent.clients.generated.models.task_candidate_view_status import (
    TaskCandidateViewStatus,
)
from campusbridge_agent.clients.generated.models.task_detail_view_matching_mode import (
    TaskDetailViewMatchingMode as MatchingMode,
)
from campusbridge_agent.clients.generated.models.task_detail_view_status import TaskDetailViewStatus
from campusbridge_agent.clients.generated.models.task_version_request import TaskVersionRequest
from campusbridge_agent.clients.generated.types import UNSET
from campusbridge_agent.clients.tasks import load_task
from campusbridge_agent.runtime import AgentRuntimeContext
from campusbridge_agent.schemas import Page, PositiveId, Size
from campusbridge_agent.tools.common import (
    BusinessTool,
    Preflight,
    PreparedWrite,
    ToolData,
    invalid,
    json_fields,
    paged,
    task_page,
    tool_result,
)
from campusbridge_agent.tools.state import (
    BusinessRuntime,
    ToolState,
    approved_params,
    locked_reference,
)
from campusbridge_agent.tools.tasks import task_card, terms_notice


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


def candidate_view(candidate: TaskCandidateView) -> ToolData:
    return json_fields(
        application_id=candidate.application_id,
        applicant_id=candidate.applicant_id,
        message=candidate.message,
        status=candidate.status,
        created_at=candidate.created_at,
        nickname=candidate.nickname,
        campus=candidate.campus,
        avatar_url=candidate.avatar_url,
        verified=candidate.verified,
        completed_count=candidate.completed_count,
        positive_rate=candidate.positive_rate,
        review_count=candidate.review_count,
    )


def matching_tools(business: BusinessApi) -> list[BusinessTool]:
    call = business.call

    def confirm_terms(title: str, risk: str, mode: MatchingMode) -> Preflight:
        async def prepare(
            context: AgentRuntimeContext,
            state: ToolState,
            *,
            task_id: int,
            message: str | None = None,
            application_id: int | None = None,
        ) -> PreparedWrite:
            selecting = application_id is not None
            task = await load_task(business, context, task_id)
            if task.status != TaskDetailViewStatus.OPEN or task.matching_mode != mode:
                raise invalid("任务招募状态或接单方式已变，请重新查看")
            if (task.requester_id == context.user_id) != selecting:
                raise invalid("请按当前任务角色选择操作")
            locked: ToolData = {
                "taskId": task_id,
                **editable_fields(task),
                "termsVersion": required(task.terms_version),
            }
            if message is not None:
                locked["message"] = message
            if application_id is not None:
                locked["applicationId"] = application_id
                seen = context.viewed
                if seen.application_id and seen.application_id != application_id:
                    raise invalid("所选申请已变化，请重新选择")
                candidates = await call(
                    context,
                    list_applications.asyncio_detailed(client=business.client, task_id=task_id),
                )
                candidate = next(
                    (
                        row
                        for row in candidates
                        if row.application_id == application_id
                        and row.status == TaskCandidateViewStatus.PENDING
                    ),
                    None,
                )
                if not candidate:
                    raise invalid("申请已失效，请重新选择有效候选人")
                locked.update(
                    json_fields(
                        applicant_id=candidate.applicant_id,
                        nickname=candidate.nickname,
                        message=candidate.message,
                    )
                )
            return PreparedWrite(title, locked, terms_notice(context, task) + risk)

        return prepare

    async def prepare_withdrawal(
        context: AgentRuntimeContext, state: ToolState, *, application_id: int
    ) -> PreparedWrite:
        seen = context.viewed.application_id
        if seen and seen != application_id:
            raise invalid("所选申请已变化，请重新选择")
        return PreparedWrite(
            "撤回接单申请", {"applicationId": application_id}, "撤回后发布者无法选定该申请。"
        )

    @tool
    async def list_my_applications(
        runtime: BusinessRuntime,
        status: PageMyApplicationsStatus | None = None,
        task_id: PositiveId | None = None,
        keyword: str | None = None,
        sort_by: PageMyApplicationsSortBy | None = None,
        page: Page = 1,
        size: Size = 5,
    ) -> Command[str]:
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
                    "task": task_card(required(row.task)),
                },
                size=size,
            ),
        )

    @tool
    async def accept_task_directly(task_id: PositiveId, runtime: BusinessRuntime) -> Command[str]:
        """在审批后承接未过期、先到先得的任务。"""
        result = await call(
            runtime.context,
            accept_direct.asyncio_detailed(
                client=business.client,
                task_id=task_id,
                body=TaskVersionRequest(
                    terms_version=locked_reference(approved_params(runtime), "termsVersion")
                ),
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
        message: Annotated[str, Field(min_length=1, max_length=300, pattern=r"\S")],
        runtime: BusinessRuntime,
    ) -> Command[str]:
        """在审批后向申请挑人的任务提交一条接单申请。"""
        result = await call(
            runtime.context,
            create_application.asyncio_detailed(
                client=business.client,
                task_id=task_id,
                body=CreateTaskApplicationRequest(
                    message=message,
                    terms_version=locked_reference(approved_params(runtime), "termsVersion"),
                ),
            ),
        )
        return tool_result(runtime, application_view(result))

    @tool
    async def withdraw_task_application(
        application_id: PositiveId, runtime: BusinessRuntime
    ) -> Command[str]:
        """在审批后撤回本人尚未处理的接单申请。"""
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
    ) -> Command[str]:
        """由任务发布者查询申请及候选人的公开评价、完成数与留言。"""
        context = runtime.context
        candidates = await call(
            context, list_applications.asyncio_detailed(client=business.client, task_id=task_id)
        )
        return tool_result(runtime, task_page(task_id, candidates, page, size, candidate_view))

    @tool
    async def select_task_applicant(
        task_id: PositiveId, application_id: PositiveId, runtime: BusinessRuntime
    ) -> Command[str]:
        """在审批后选定目标待处理申请并开始履约。"""
        result = await call(
            runtime.context,
            accept_application.asyncio_detailed(
                client=business.client,
                task_id=task_id,
                application_id=application_id,
                body=TaskVersionRequest(
                    terms_version=locked_reference(approved_params(runtime), "termsVersion")
                ),
            ),
        )
        return tool_result(runtime, application_view(result))

    return [
        BusinessTool(list_my_applications),
        BusinessTool(
            accept_task_directly,
            confirm_terms("直接接单", "接单后进入履约。", MatchingMode.DIRECT_ACCEPT),
            verified_only=True,
        ),
        BusinessTool(
            submit_task_application,
            confirm_terms("提交接单申请", "发布者会收到申请留言。", MatchingMode.APPLICATION),
            verified_only=True,
        ),
        BusinessTool(withdraw_task_application, prepare_withdrawal),
        BusinessTool(list_task_applications),
        BusinessTool(
            select_task_applicant,
            confirm_terms(
                "选定任务申请者",
                "选定后进入履约，其余待处理申请自动拒绝。",
                MatchingMode.APPLICATION,
            ),
        ),
    ]
