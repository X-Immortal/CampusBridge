from typing import Annotated, Any

from langchain.tools import ToolRuntime, tool
from langchain_core.tools import BaseTool
from langgraph.types import Command
from pydantic import Field

from campusbridge_agent.auth import AgentRuntimeContext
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
from campusbridge_agent.clients.generated.api.tasks import list_my_tasks as my_tasks
from campusbridge_agent.clients.generated.models.create_task_application_request import (
    CreateTaskApplicationRequest,
)
from campusbridge_agent.clients.generated.models.list_my_tasks_category import ListMyTasksCategory
from campusbridge_agent.clients.generated.models.list_my_tasks_role import ListMyTasksRole
from campusbridge_agent.clients.generated.models.list_my_tasks_sort_by import ListMyTasksSortBy
from campusbridge_agent.clients.generated.models.list_my_tasks_status import ListMyTasksStatus
from campusbridge_agent.clients.generated.models.page_my_applications_sort_by import (
    PageMyApplicationsSortBy,
)
from campusbridge_agent.clients.generated.models.page_my_applications_status import (
    PageMyApplicationsStatus,
)
from campusbridge_agent.clients.generated.models.task_candidate_view_status import (
    TaskCandidateViewStatus,
)
from campusbridge_agent.clients.generated.models.task_detail_view import TaskDetailView
from campusbridge_agent.clients.generated.models.task_detail_view_matching_mode import (
    TaskDetailViewMatchingMode as MatchingMode,
)
from campusbridge_agent.clients.generated.models.task_detail_view_status import TaskDetailViewStatus
from campusbridge_agent.clients.generated.models.task_version_request import TaskVersionRequest
from campusbridge_agent.clients.generated.types import UNSET
from campusbridge_agent.clients.tasks import load_task
from campusbridge_agent.schemas import Page, PositiveId, Size
from campusbridge_agent.tools.common import (
    Preflight,
    PreparedWrite,
    clipped,
    invalid,
    paged,
    project,
    require_verified,
    tool_result,
)
from campusbridge_agent.tools.tasks import CARD_FIELDS, terms_notice

TASK_FIELDS = (
    *CARD_FIELDS,
    "candidateCount",
    "rejectionReason",
    "cancellationReason",
    "escrowStatus",
    "autoConfirmAt",
    "cancellationAt",
    "myRole",
    "description",
    "completionStandard",
    "requesterId",
    "requesterName",
    "providerId",
    "providerName",
    "createdAt",
)
APPLICATION_FIELDS = (
    "id",
    "applicationId",
    "applicantId",
    "taskId",
    "message",
    "termsVersion",
    "handledAt",
    "status",
    "createdAt",
)


def task_projection(task: TaskDetailView) -> dict[str, Any]:
    data = project(task, *TASK_FIELDS)
    data["routeHintAvailable"] = bool(task.route_hint)
    for key, reputation in (
        ("requesterReputation", task.requester_reputation),
        ("providerReputation", task.provider_reputation),
    ):
        if reputation:
            data[key] = project(
                reputation, "userId", "verified", "completedCount", "positiveRate", "reviewCount"
            )
    return data


def task_reference(task: TaskDetailView) -> dict[str, Any]:
    ref = {"task_id": required(task.id)}
    if task.terms_version:
        ref["terms_version"] = task.terms_version
    return ref


def matching_tools(business: BusinessApi) -> tuple[list[BaseTool], dict[str, Preflight]]:
    call = business.call

    def confirm_terms(title: str, risk: str, mode: MatchingMode) -> Preflight:
        async def prepare(context: AgentRuntimeContext, state: dict, args: dict) -> PreparedWrite:
            selecting = "application_id" in args
            if not selecting:
                require_verified(context)
            task = await load_task(business, context, args["task_id"])
            if task.status != TaskDetailViewStatus.OPEN or task.matching_mode != mode:
                raise invalid("任务招募状态或接单方式已变，请重新查看")
            if (task.requester_id == context.user_id) != selecting:
                raise invalid("请按当前任务角色选择操作")
            locked = {
                **args,
                **editable_fields(task),
                "terms_version": required(task.terms_version),
            }
            if selecting:
                seen = context.viewed
                if seen.application_id and seen.application_id != args["application_id"]:
                    raise invalid("所选申请已变化，请重新选择")
                candidates = await call(
                    context,
                    list_applications.asyncio_detailed(
                        client=business.client, task_id=args["task_id"]
                    ),
                )
                candidate = next(
                    (
                        row
                        for row in candidates
                        if row.application_id == args["application_id"]
                        and row.status == TaskCandidateViewStatus.PENDING
                    ),
                    None,
                )
                if not candidate:
                    raise invalid("申请已失效，请重新选择有效候选人")
                locked.update(project(candidate, "applicantId", "nickname", "message"))
            return PreparedWrite.from_args(title, locked, terms_notice(context, task) + risk)

        return prepare

    async def prepare_withdrawal(
        context: AgentRuntimeContext, state: dict, args: dict
    ) -> PreparedWrite:
        seen = context.viewed.application_id
        if seen and seen != args["application_id"]:
            raise invalid("所选申请已变化，请重新选择")
        return PreparedWrite.from_args("撤回接单申请", args, "撤回后发布者无法选定该申请。")

    @tool
    async def get_task_detail(
        task_id: PositiveId, runtime: ToolRuntime[AgentRuntimeContext]
    ) -> Command:
        """查看任务需求、发布者和接单者、招募与履约状态。"""
        task = await load_task(business, runtime.context, task_id)
        return tool_result(runtime, task_projection(task), active_task_context=task_reference(task))

    @tool
    async def list_my_tasks(
        runtime: ToolRuntime[AgentRuntimeContext],
        role: ListMyTasksRole | None = None,
        status: ListMyTasksStatus | None = None,
        category: ListMyTasksCategory | None = None,
        sort_by: ListMyTasksSortBy | None = None,
        keyword: str | None = None,
        page: Page = 1,
        size: Size = 5,
    ) -> dict[str, Any]:
        """按发布者或接单者角色、状态、品类和关键词查询本人任务。"""
        result = await call(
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
        return paged(result, lambda row: project(row, *TASK_FIELDS), size=size)

    @tool
    async def list_my_applications(
        runtime: ToolRuntime[AgentRuntimeContext],
        status: PageMyApplicationsStatus | None = None,
        task_id: PositiveId | None = None,
        keyword: str | None = None,
        sort_by: PageMyApplicationsSortBy | None = None,
        page: Page = 1,
        size: Size = 5,
    ) -> dict[str, Any]:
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
        return paged(
            result,
            lambda row: {
                "application": project(row.application, *APPLICATION_FIELDS),
                "task": project(row.task, *CARD_FIELDS),
            },
            size=size,
        )

    @tool
    async def accept_task_directly(
        task_id: PositiveId, runtime: ToolRuntime[AgentRuntimeContext]
    ) -> Command:
        """在审批后承接未过期、先到先得的任务。"""
        result = await call(
            runtime.context,
            accept_direct.asyncio_detailed(
                client=business.client,
                task_id=task_id,
                body=TaskVersionRequest(
                    terms_version=runtime.state["pending_approval"]["locked_params"]["termsVersion"]
                ),
            ),
        )
        return tool_result(
            runtime, project(result, "id", "taskId", "status", "acceptedAt", "title")
        )

    @tool
    async def submit_task_application(
        task_id: PositiveId,
        message: Annotated[str, Field(min_length=1, max_length=300, pattern=r"\S")],
        runtime: ToolRuntime[AgentRuntimeContext],
    ) -> Command:
        """在审批后向申请挑人的任务提交一条接单申请。"""
        result = await call(
            runtime.context,
            create_application.asyncio_detailed(
                client=business.client,
                task_id=task_id,
                body=CreateTaskApplicationRequest(
                    message=message,
                    terms_version=runtime.state["pending_approval"]["locked_params"][
                        "termsVersion"
                    ],
                ),
            ),
        )
        return tool_result(runtime, project(result, *APPLICATION_FIELDS))

    @tool
    async def withdraw_task_application(
        application_id: PositiveId, runtime: ToolRuntime[AgentRuntimeContext]
    ) -> Command:
        """在审批后撤回本人尚未处理的接单申请。"""
        result = await call(
            runtime.context,
            withdraw_application.asyncio_detailed(
                client=business.client, application_id=application_id
            ),
        )
        return tool_result(runtime, project(result, *APPLICATION_FIELDS))

    @tool
    async def list_task_applications(
        task_id: PositiveId,
        runtime: ToolRuntime[AgentRuntimeContext],
        page: Page = 1,
        size: Size = 5,
    ) -> dict[str, Any]:
        """由任务发布者查询申请及候选人的公开评价、完成数与留言。"""
        context = runtime.context
        candidates = await call(
            context, list_applications.asyncio_detailed(client=business.client, task_id=task_id)
        )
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
            runtime.context,
            accept_application.asyncio_detailed(
                client=business.client,
                task_id=task_id,
                application_id=application_id,
                body=TaskVersionRequest(
                    terms_version=runtime.state["pending_approval"]["locked_params"]["termsVersion"]
                ),
            ),
        )
        return tool_result(runtime, project(result, *APPLICATION_FIELDS))

    return [
        get_task_detail,
        list_my_tasks,
        list_my_applications,
        accept_task_directly,
        submit_task_application,
        withdraw_task_application,
        list_task_applications,
        select_task_applicant,
    ], {
        "accept_task_directly": confirm_terms(
            "直接接单", "接单后进入履约。", MatchingMode.DIRECT_ACCEPT
        ),
        "submit_task_application": confirm_terms(
            "提交接单申请", "发布者会收到申请留言。", MatchingMode.APPLICATION
        ),
        "withdraw_task_application": prepare_withdrawal,
        "select_task_applicant": confirm_terms(
            "选定任务申请者", "选定后进入履约，其余待处理申请自动拒绝。", MatchingMode.APPLICATION
        ),
    }
