from typing import Any

from langchain.tools import tool
from langgraph.types import Command
from pydantic import StrictBool

from campusbridge_agent.clients.business_api import BusinessApi, BusinessApiError, required
from campusbridge_agent.clients.drafts import (
    DraftFields,
    draft_lock,
    editable_fields,
)
from campusbridge_agent.clients.generated.api.tasks import (
    cancel_task as cancel_task_api,
)
from campusbridge_agent.clients.generated.api.tasks import (
    create_task_draft,
    list_tasks,
)
from campusbridge_agent.clients.generated.api.tasks import edit_task as edit_task_api
from campusbridge_agent.clients.generated.api.tasks import list_my_tasks as my_tasks
from campusbridge_agent.clients.generated.models.edit_task_request import EditTaskRequest
from campusbridge_agent.clients.generated.models.list_my_tasks_category import ListMyTasksCategory
from campusbridge_agent.clients.generated.models.list_my_tasks_role import ListMyTasksRole
from campusbridge_agent.clients.generated.models.list_my_tasks_sort_by import ListMyTasksSortBy
from campusbridge_agent.clients.generated.models.list_my_tasks_status import ListMyTasksStatus
from campusbridge_agent.clients.generated.models.list_tasks_campus import ListTasksCampus
from campusbridge_agent.clients.generated.models.list_tasks_category import ListTasksCategory
from campusbridge_agent.clients.generated.models.list_tasks_reward_type import ListTasksRewardType
from campusbridge_agent.clients.generated.models.list_tasks_sort_by import ListTasksSortBy
from campusbridge_agent.clients.generated.models.save_task_draft_request import SaveTaskDraftRequest
from campusbridge_agent.clients.generated.models.task_detail_view import TaskDetailView
from campusbridge_agent.clients.generated.models.task_detail_view_reward_type import (
    TaskDetailViewRewardType,
)
from campusbridge_agent.clients.generated.models.task_detail_view_status import TaskDetailViewStatus
from campusbridge_agent.clients.generated.models.task_draft_view import TaskDraftView
from campusbridge_agent.clients.generated.models.task_list_item_view_status import (
    TaskListItemViewStatus as TaskStatus,
)
from campusbridge_agent.clients.generated.types import UNSET
from campusbridge_agent.clients.tasks import load_task
from campusbridge_agent.errors import AgentErrorCode
from campusbridge_agent.runtime import AgentRuntimeContext
from campusbridge_agent.schemas import Page, PositiveId, Size
from campusbridge_agent.tools.common import (
    BusinessTool,
    PreparedWrite,
    check_selected_task,
    invalid,
    paged,
    project,
    require_verified,
    tool_result,
)
from campusbridge_agent.tools.drafts import parallel_drafts, require_publish_fields, select_draft
from campusbridge_agent.tools.state import (
    ActiveTaskContext,
    BusinessRuntime,
    ToolState,
    approved_params,
    parallel_calls,
)

CARD_FIELDS = (
    "id",
    "title",
    "category",
    "matchingMode",
    "rewardType",
    "rewardAmount",
    "rewardDescription",
    "campus",
    "location",
    "deliveryLocation",
    "termsVersion",
    "requiresProof",
    "deadline",
    "deliveryDeadline",
    "status",
)


CANCELLATION_FIELDS = ("status", "termsVersion", "candidateCount")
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


def task_reference(task: TaskDetailView) -> ActiveTaskContext:
    ref: ActiveTaskContext = {"task_id": required(task.id)}
    if task.terms_version:
        ref["terms_version"] = task.terms_version
    if task.my_role:
        ref["role_in_task"] = task.my_role
    return ref


def task_result(
    runtime: BusinessRuntime, result: dict[str, Any], ref: ActiveTaskContext
) -> Command:
    if runtime.context.selection.task_id not in (None, ref["task_id"]) or parallel_calls(
        runtime, {"get_task_detail", "get_fulfillment_detail"}
    ):
        return tool_result(runtime, result)
    return tool_result(runtime, result, active_task_context=ref)


def terms_notice(context: AgentRuntimeContext, task: TaskDetailView) -> str:
    seen = context.viewed
    if seen.task_id == task.id and seen.terms_version and seen.terms_version != task.terms_version:
        return "任务约定已更新，请重新核对全部内容。"
    return "请核对当前完整约定。"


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
    ) -> dict[str, Any]:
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
        return paged(response, lambda item: project(item, *CARD_FIELDS), size=size)

    @tool
    async def get_task_detail(task_id: PositiveId, runtime: BusinessRuntime) -> Command:
        """查看任务需求、发布者和接单者、招募与履约状态。"""
        task = await load_task(business, runtime.context, task_id)
        return task_result(runtime, task_projection(task), task_reference(task))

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
    ) -> dict[str, Any]:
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
        return paged(result, lambda row: project(row, *TASK_FIELDS), size=size)

    async def owned_task(context: AgentRuntimeContext, task_id: int) -> TaskDetailView:
        task = await load_task(business, context, task_id)
        if task.requester_id != context.user_id:
            raise BusinessApiError(AgentErrorCode.ACCESS_DENIED, "仅发布者可操作本人任务")
        return task

    async def prepare_edit(
        context: AgentRuntimeContext, state: ToolState, args: dict[str, Any]
    ) -> PreparedWrite:
        task = await owned_task(context, args["task_id"])
        if task.status != TaskDetailViewStatus.OPEN or task.candidate_count:
            raise invalid("仅招募中且无有效申请的任务可修改，请查看最新任务")
        patch = args["fields"]
        fields = editable_fields(task)
        if any(
            key in patch and patch[key] != fields.get(key) for key in ("rewardType", "rewardAmount")
        ):
            raise invalid("报酬类型和金额已锁定，更改报酬需取消后另发")
        fields.update(patch)
        require_publish_fields(fields)
        notice = "保存后重新检查内容，可能转为待审核。"
        if task.route_hint:
            notice += "沿用原私密交付提示，请在原生详情核对。"
        return PreparedWrite(
            "编辑招募中的任务",
            {
                "taskId": args["task_id"],
                "termsVersion": required(task.terms_version),
                "routeHintAvailable": bool(task.route_hint),
                **{k: v for k, v in fields.items() if v is not None},
            },
            terms_notice(context, task) + notice,
        )

    @tool
    async def edit_task(
        task_id: PositiveId, fields: DraftFields, runtime: BusinessRuntime
    ) -> Command:
        """审批后修改本人招募中的任务，fields 仅传本次修改，不更改报酬类型或金额。"""
        body = approved_params(runtime).copy()
        body.pop("taskId")
        if body.pop("routeHintAvailable", True):
            task = await load_task(business, runtime.context, task_id)
            if task.terms_version != body["termsVersion"]:
                raise BusinessApiError(AgentErrorCode.APPROVAL_STALE, "任务约定已更新，请重新核对")
            body.update(project(task, "routeHint"))
        result = await business.call(
            runtime.context,
            edit_task_api.asyncio_detailed(
                client=business.client, task_id=task_id, body=EditTaskRequest.from_dict(body)
            ),
        )
        return tool_result(
            runtime,
            project(result, *CARD_FIELDS),
            active_task_context={
                "task_id": task_id,
                "terms_version": required(result.terms_version),
            },
        )

    async def copy_draft(context: AgentRuntimeContext, task: TaskDetailView) -> TaskDraftView:
        fields = editable_fields(task)
        fields.pop("deadline", None)
        fields.pop("deliveryDeadline", None)
        return await business.call(
            context,
            create_task_draft.asyncio_detailed(
                client=business.client, body=SaveTaskDraftRequest.from_dict(fields)
            ),
        )

    @tool
    async def copy_task_to_draft(task_id: PositiveId, runtime: BusinessRuntime) -> Command:
        """用户明确要求另存草稿时复制本人已结束的任务，重新填写期限和私密提示，发布须另行确认。"""
        if parallel_drafts(runtime):
            raise invalid("请单独提交一次草稿修改")
        check_selected_task(runtime.context, task_id)
        task = await owned_task(runtime.context, task_id)
        if task.status not in {
            TaskDetailViewStatus.REJECTED,
            TaskDetailViewStatus.CANCELLED,
            TaskDetailViewStatus.COMPLETED,
        }:
            raise invalid("请从已驳回、已取消或已完成的任务复制需求")
        draft = await copy_draft(runtime.context, task)
        return select_draft(runtime, draft, {**draft_lock(draft), **editable_fields(draft)})

    async def prepare_cancel(
        context: AgentRuntimeContext, state: ToolState, args: dict[str, Any]
    ) -> PreparedWrite:
        task = await owned_task(context, args["task_id"])
        if task.status not in {TaskDetailViewStatus.PENDING_REVIEW, TaskDetailViewStatus.OPEN}:
            raise invalid("仅待审或招募中的任务可直接取消，履约中请协商解除或申请平台介入")
        risk = terms_notice(context, task) + "取消后关闭招募或审核。"
        if task.candidate_count:
            risk += f"现有 {task.candidate_count} 份有效申请将失效。"
        if task.reward_type == TaskDetailViewRewardType.ONLINE:
            risk += f"已托管的 {task.reward_amount} 元报酬将退回发布者。"
        if args.get("prefill_new_draft"):
            risk += "另存新草稿，需重新填写期限、核对私密提示并单独确认发布。"
        return PreparedWrite.from_args(
            "取消任务",
            {
                **args,
                **editable_fields(task),
                **project(task, *CANCELLATION_FIELDS),
            },
            risk,
        )

    @tool
    async def cancel_task(
        task_id: PositiveId,
        runtime: BusinessRuntime,
        prefill_new_draft: StrictBool = False,
    ) -> Command:
        """审批后取消本人待审或招募中的任务，可将原字段预填为新草稿。"""
        context = runtime.context
        locked = approved_params(runtime)
        task = await load_task(business, context, task_id)
        current = project(task, *CANCELLATION_FIELDS)
        if any(current.get(key) != locked.get(key) for key in CANCELLATION_FIELDS):
            raise BusinessApiError(
                AgentErrorCode.APPROVAL_STALE, "任务或申请已更新，请重新确认取消"
            )
        await business.call(
            context,
            cancel_task_api.asyncio_detailed(client=business.client, task_id=task_id),
            optional=True,
        )
        outcome: dict[str, Any] = {"taskId": task_id, "status": TaskStatus.CANCELLED}
        if not prefill_new_draft:
            return tool_result(runtime, outcome)
        try:
            require_verified(context)
            draft = await copy_draft(context, task)
            outcome["draftId"] = required(draft.id)
        except BusinessApiError as exc:
            return tool_result(runtime, {**outcome, "prefillError": exc.code})
        return select_draft(runtime, draft, outcome)

    return [
        BusinessTool(search_open_tasks),
        BusinessTool(get_task_detail),
        BusinessTool(list_my_tasks),
        BusinessTool(cancel_task, prepare_cancel),
        BusinessTool(edit_task, prepare_edit, verified_only=True),
        BusinessTool(copy_task_to_draft, verified_only=True),
    ]
