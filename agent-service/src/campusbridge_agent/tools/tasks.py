from langchain.tools import tool
from langgraph.types import Command
from pydantic import StrictBool

from campusbridge_agent.clients.business_api import BusinessApi, BusinessApiError, required
from campusbridge_agent.clients.drafts import (
    DraftFields,
    draft_lock,
    editable_fields,
    save_draft,
)
from campusbridge_agent.clients.generated.api.tasks import (
    cancel_task as cancel_task_api,
)
from campusbridge_agent.clients.generated.api.tasks import edit_task as edit_task_api
from campusbridge_agent.clients.generated.api.tasks import list_my_tasks as my_tasks
from campusbridge_agent.clients.generated.api.tasks import (
    list_tasks,
)
from campusbridge_agent.clients.generated.models.applied_task_view import AppliedTaskView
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
from campusbridge_agent.clients.generated.models.task_list_item_view import TaskListItemView
from campusbridge_agent.clients.generated.models.task_view import TaskView
from campusbridge_agent.clients.generated.types import UNSET
from campusbridge_agent.clients.tasks import load_task
from campusbridge_agent.errors import AgentErrorCode
from campusbridge_agent.runtime import AgentRuntimeContext
from campusbridge_agent.schemas import Page, PositiveId, Size
from campusbridge_agent.tools.common import (
    BusinessTool,
    PreparedWrite,
    ToolData,
    check_selected_task,
    invalid,
    json_fields,
    paged,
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


def task_card(task: TaskListItemView | TaskDetailView | AppliedTaskView | TaskView) -> ToolData:
    return json_fields(
        id=task.id,
        title=task.title,
        category=task.category,
        matching_mode=task.matching_mode,
        reward_type=task.reward_type,
        reward_amount=task.reward_amount,
        reward_description=task.reward_description,
        campus=task.campus,
        location=task.location,
        delivery_location=task.delivery_location,
        terms_version=task.terms_version,
        requires_proof=task.requires_proof,
        deadline=task.deadline,
        delivery_deadline=task.delivery_deadline,
        status=task.status,
    )


def task_summary(task: TaskListItemView | TaskDetailView) -> ToolData:
    return {
        **task_card(task),
        **json_fields(
            candidate_count=task.candidate_count,
            rejection_reason=task.rejection_reason,
            cancellation_reason=task.cancellation_reason,
            description=task.description,
            completion_standard=task.completion_standard,
            requester_id=task.requester_id,
            requester_name=task.requester_name,
            provider_id=task.provider_id,
            provider_name=task.provider_name,
            created_at=task.created_at,
        ),
    }


def cancellation_state(task: TaskDetailView) -> ToolData:
    return json_fields(
        status=required(task.status),
        terms_version=required(task.terms_version),
        candidate_count=task.candidate_count if task.candidate_count is not UNSET else None,
    )


def task_projection(task: TaskDetailView) -> ToolData:
    data = task_summary(task)
    data.update(
        json_fields(
            escrow_status=task.escrow_status,
            auto_confirm_at=task.auto_confirm_at,
            cancellation_at=task.cancellation_at,
            my_role=task.my_role,
        )
    )
    data["routeHintAvailable"] = bool(task.route_hint)
    for key, reputation in (
        ("requesterReputation", task.requester_reputation),
        ("providerReputation", task.provider_reputation),
    ):
        if reputation:
            data[key] = json_fields(
                user_id=reputation.user_id,
                verified=reputation.verified,
                completed_count=reputation.completed_count,
                positive_rate=reputation.positive_rate,
                review_count=reputation.review_count,
            )
    return data


def task_reference(task: TaskDetailView) -> ActiveTaskContext:
    ref: ActiveTaskContext = {"task_id": required(task.id)}
    if task.terms_version:
        ref["terms_version"] = task.terms_version
    if task.my_role:
        ref["role_in_task"] = task.my_role
    return ref


def task_result(runtime: BusinessRuntime, result: ToolData, ref: ActiveTaskContext) -> Command[str]:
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
    ) -> Command[str]:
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
        return tool_result(runtime, paged(response, task_card, size=size))

    @tool
    async def get_task_detail(task_id: PositiveId, runtime: BusinessRuntime) -> Command[str]:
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
    ) -> Command[str]:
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
        return tool_result(runtime, paged(result, task_summary, size=size))

    async def owned_task(context: AgentRuntimeContext, task_id: int) -> TaskDetailView:
        task = await load_task(business, context, task_id)
        if task.requester_id != context.user_id:
            raise BusinessApiError(AgentErrorCode.ACCESS_DENIED, "仅发布者可操作本人任务")
        return task

    async def prepare_edit(
        context: AgentRuntimeContext, state: ToolState, *, task_id: int, fields: DraftFields
    ) -> PreparedWrite:
        task = await owned_task(context, task_id)
        if task.status != TaskDetailViewStatus.OPEN or task.candidate_count:
            raise invalid("仅招募中且无有效申请的任务可修改，请查看最新任务")
        patch = fields.patch()
        updated = editable_fields(task)
        if any(
            key in patch and patch[key] != updated.get(key)
            for key in ("rewardType", "rewardAmount")
        ):
            raise invalid("报酬类型和金额已锁定，更改报酬需取消后另发")
        updated.update(patch)
        require_publish_fields(updated)
        notice = "保存后重新检查内容，可能转为待审核。"
        if task.route_hint:
            notice += "沿用原私密交付提示，请在原生详情核对。"
        return PreparedWrite(
            "编辑招募中的任务",
            {
                "taskId": task_id,
                "termsVersion": required(task.terms_version),
                "routeHintAvailable": bool(task.route_hint),
                **{k: v for k, v in updated.items() if v is not None},
            },
            terms_notice(context, task) + notice,
        )

    @tool
    async def edit_task(
        task_id: PositiveId, fields: DraftFields, runtime: BusinessRuntime
    ) -> Command[str]:
        """审批后修改本人招募中的任务，fields 仅传本次修改，不更改报酬类型或金额。"""
        body = approved_params(runtime).copy()
        body.pop("taskId")
        if body.pop("routeHintAvailable"):
            task = await load_task(business, runtime.context, task_id)
            if task.terms_version != body["termsVersion"]:
                raise BusinessApiError(AgentErrorCode.APPROVAL_STALE, "任务约定已更新，请重新核对")
            body.update(
                json_fields(
                    route_hint=task.route_hint,
                )
            )
        result = await business.call(
            runtime.context,
            edit_task_api.asyncio_detailed(
                client=business.client, task_id=task_id, body=EditTaskRequest.from_dict(body)
            ),
        )
        return tool_result(
            runtime,
            task_card(result),
            active_task_context={
                "task_id": task_id,
                "terms_version": required(result.terms_version),
            },
        )

    async def copy_draft(context: AgentRuntimeContext, task: TaskDetailView) -> TaskDraftView:
        fields = editable_fields(task)
        fields.pop("deadline", None)
        fields.pop("deliveryDeadline", None)
        return await save_draft(business, context, SaveTaskDraftRequest.from_dict(fields))

    @tool
    async def copy_task_to_draft(task_id: PositiveId, runtime: BusinessRuntime) -> Command[str]:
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
        context: AgentRuntimeContext, state: ToolState, *, task_id: int, prefill_new_draft: bool
    ) -> PreparedWrite:
        task = await owned_task(context, task_id)
        if task.status not in {TaskDetailViewStatus.PENDING_REVIEW, TaskDetailViewStatus.OPEN}:
            raise invalid("仅待审或招募中的任务可直接取消，履约中请协商解除或申请平台介入")
        risk = terms_notice(context, task) + "取消后关闭招募或审核。"
        if task.candidate_count:
            risk += f"现有 {task.candidate_count} 份有效申请将失效。"
        if task.reward_type == TaskDetailViewRewardType.ONLINE:
            risk += f"已托管的 {task.reward_amount} 元报酬将退回发布者。"
        if prefill_new_draft:
            risk += "另存新草稿，需重新填写期限、核对私密提示并单独确认发布。"
        locked = {"taskId": task_id, **editable_fields(task), **cancellation_state(task)}
        if prefill_new_draft:
            locked["prefillNewDraft"] = True
        return PreparedWrite("取消任务", locked, risk)

    @tool
    async def cancel_task(
        task_id: PositiveId,
        runtime: BusinessRuntime,
        prefill_new_draft: StrictBool = False,
    ) -> Command[str]:
        """审批后取消本人待审或招募中的任务，可将原字段预填为新草稿。"""
        context = runtime.context
        locked = approved_params(runtime)
        task = await load_task(business, context, task_id)
        current = cancellation_state(task)
        if any(locked.get(key) != value for key, value in current.items()):
            raise BusinessApiError(
                AgentErrorCode.APPROVAL_STALE, "任务或申请已更新，请重新确认取消"
            )
        await business.call(
            context,
            cancel_task_api.asyncio_detailed(client=business.client, task_id=task_id),
            optional=True,
        )
        outcome: ToolData = {"taskId": task_id, "status": TaskDetailViewStatus.CANCELLED}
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
