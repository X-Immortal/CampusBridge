import asyncio
from dataclasses import replace
from typing import Any

import attrs
from langchain.tools import ToolRuntime, tool
from langchain_core.messages import AIMessage
from langgraph.types import Command
from pydantic import StrictBool
from pydantic.alias_generators import to_camel

from campusbridge_agent.auth import AgentRuntimeContext
from campusbridge_agent.clients.business_api import BusinessApi, BusinessApiError, required
from campusbridge_agent.clients.drafts import (
    DraftFields,
    RewardType,
    draft_lock,
    editable_fields,
    load_draft,
)
from campusbridge_agent.clients.generated.api.points import account
from campusbridge_agent.clients.generated.api.tasks import (
    cancel_task as cancel_task_api,
)
from campusbridge_agent.clients.generated.api.tasks import (
    create_task_draft,
    list_tasks,
    page_task_drafts,
    publish_task_draft,
    update_task_draft,
)
from campusbridge_agent.clients.generated.api.tasks import delete_task_draft as delete_draft_api
from campusbridge_agent.clients.generated.api.tasks import edit_task as edit_task_api
from campusbridge_agent.clients.generated.api.users import get_my_profile
from campusbridge_agent.clients.generated.api.verifications import get_my_verification
from campusbridge_agent.clients.generated.models.create_task_request import CreateTaskRequest
from campusbridge_agent.clients.generated.models.edit_task_request import EditTaskRequest
from campusbridge_agent.clients.generated.models.list_tasks_campus import ListTasksCampus
from campusbridge_agent.clients.generated.models.list_tasks_category import ListTasksCategory
from campusbridge_agent.clients.generated.models.list_tasks_reward_type import ListTasksRewardType
from campusbridge_agent.clients.generated.models.list_tasks_sort_by import ListTasksSortBy
from campusbridge_agent.clients.generated.models.page_task_drafts_sort_by import (
    PageTaskDraftsSortBy,
)
from campusbridge_agent.clients.generated.models.save_task_draft_request import SaveTaskDraftRequest
from campusbridge_agent.clients.generated.models.task_detail_view import TaskDetailView
from campusbridge_agent.clients.generated.models.task_detail_view_reward_type import (
    TaskDetailViewRewardType,
)
from campusbridge_agent.clients.generated.models.task_detail_view_status import TaskDetailViewStatus
from campusbridge_agent.clients.generated.models.task_draft_view import TaskDraftView
from campusbridge_agent.clients.generated.models.task_draft_view_reward_type import (
    TaskDraftViewRewardType,
)
from campusbridge_agent.clients.generated.models.task_list_item_view_status import (
    TaskListItemViewStatus as TaskStatus,
)
from campusbridge_agent.clients.generated.types import UNSET
from campusbridge_agent.clients.tasks import load_task
from campusbridge_agent.errors import AgentErrorCode
from campusbridge_agent.schemas import ApprovalParams, Page, PositiveId, Size
from campusbridge_agent.tools.common import (
    BusinessTool,
    PreparedWrite,
    clipped,
    invalid,
    paged,
    project,
    require_verified,
    tool_result,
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


def require_publish_fields(fields: dict) -> None:
    required_keys = [
        to_camel(field.name)
        for field in attrs.fields(CreateTaskRequest)
        if field.init and field.default is attrs.NOTHING
    ]
    if fields.get("rewardType") == RewardType.ONLINE:
        required_keys.append("rewardAmount")
    if fields.get("rewardType") == RewardType.OFFLINE:
        required_keys.append("rewardDescription")
    missing = [
        key for key in required_keys if fields.get(key) is None or not str(fields[key]).strip()
    ]
    if missing:
        raise invalid("请先补充任务字段 " + "、".join(missing))


def terms_notice(context: AgentRuntimeContext, task: TaskDetailView) -> str:
    seen = context.viewed
    if seen.task_id == task.id and seen.terms_version and seen.terms_version != task.terms_version:
        return "任务约定已更新，请重新核对全部内容。"
    return "请核对当前完整约定。"


def draft_target(
    context: AgentRuntimeContext, requested: int | None, active: int | None
) -> int | None:
    selected = context.selection.draft_id
    if selected and requested and selected != requested:
        raise invalid("请按用户选中的草稿操作")
    return selected or requested or active


def parallel_drafts(runtime: ToolRuntime[AgentRuntimeContext]) -> bool:
    message = runtime.state["messages"][-1]
    return (
        isinstance(message, AIMessage)
        and sum(
            call["name"] in {"get_task_draft", "save_task_draft", "copy_task_to_draft"}
            for call in message.tool_calls
        )
        > 1
    )


def task_tools(business: BusinessApi) -> list[BusinessTool]:
    async def prepare_draft(
        context: AgentRuntimeContext, state: dict, args: dict, *, publish: bool
    ) -> PreparedWrite:
        draft_id = draft_target(context, args.get("draft_id"), state.get("active_draft_id"))
        if draft_id is None:
            raise BusinessApiError(AgentErrorCode.VALIDATION_FAILED, "请先选择草稿")
        draft = await load_draft(business, context, draft_id)
        fields = editable_fields(draft)
        viewed = context.viewed
        changed = viewed.draft_id == draft_id and viewed.draft_version != draft.draft_version
        risk = "草稿已更新，请重新核对。" if changed else ""
        if publish:
            require_publish_fields(fields)
            risk += "提交后按内容检查结果公开或送审。"
            if draft.reward_type == TaskDraftViewRewardType.ONLINE:
                risk += f"线上报酬 {draft.reward_amount} 元，提交成功后冻结 {draft.reward_amount} 积分。"
        else:
            risk += "草稿会从个人草稿箱移除。"
        if draft.route_hint:
            risk += "请在原生草稿页核对私密交付提示。"
        return PreparedWrite(
            "发布任务" if publish else "删除草稿",
            {**draft_lock(draft), **fields, "routeHintAvailable": bool(draft.route_hint)},
            risk,
        )

    async def restore_draft(
        context: AgentRuntimeContext, locked: ApprovalParams
    ) -> AgentRuntimeContext | None:
        draft_id = locked["draftId"]
        assert isinstance(draft_id, int)
        try:
            draft = await load_draft(business, context, draft_id)
        except BusinessApiError as exc:
            if exc.http_status == 404:
                return None
            raise
        if any(locked.get(key) != value for key, value in draft_lock(draft).items()):
            return None
        return replace(context, approved_draft=draft)

    async def prep_publish(context: AgentRuntimeContext, state: dict, args: dict) -> PreparedWrite:
        return await prepare_draft(context, state, args, publish=True)

    async def prep_delete(context: AgentRuntimeContext, state: dict, args: dict) -> PreparedWrite:
        return await prepare_draft(context, state, args, publish=False)

    def reference(
        runtime: ToolRuntime[AgentRuntimeContext], draft_id: int | None, result: dict
    ) -> Command:
        return tool_result(
            runtime,
            result,
            active_draft_id=draft_id,
            active_draft_version=result.get("draftVersion"),
        )

    @tool
    async def get_my_account_overview(runtime: ToolRuntime[AgentRuntimeContext]) -> dict[str, Any]:
        """读取本人当前账户、实名状态、信用和积分签到情况。"""
        context = runtime.context
        profile, points, verification = await asyncio.gather(
            business.call(context, get_my_profile.asyncio_detailed(client=business.client)),
            business.call(context, account.asyncio_detailed(client=business.client)),
            business.call(
                context, get_my_verification.asyncio_detailed(client=business.client), optional=True
            ),
        )
        return clipped(
            {
                **project(profile, "nickname", "campus", "verified"),
                **project(points, "balance", "frozenBalance", "checkedInToday"),
                "verification": project(verification, "status", "rejectReason"),
            }
        )

    @tool
    async def list_my_task_drafts(
        runtime: ToolRuntime[AgentRuntimeContext],
        keyword: str | None = None,
        sort_by: PageTaskDraftsSortBy | None = None,
        page: Page = 1,
        size: Size = 5,
    ) -> dict[str, Any]:
        """按关键词分页查询本人草稿摘要和版本。"""
        drafts = await business.call(
            runtime.context,
            page_task_drafts.asyncio_detailed(
                client=business.client,
                keyword=keyword or UNSET,
                sort_by=sort_by or UNSET,
                page=page,
                size=size,
            ),
        )
        return paged(
            drafts,
            lambda draft: {
                "draftId": required(draft.id),
                **project(draft, "title", "category", "updatedAt", "draftVersion"),
            },
            size=size,
        )

    @tool
    async def search_open_tasks(
        runtime: ToolRuntime[AgentRuntimeContext],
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
    async def get_task_draft(
        draft_id: PositiveId, runtime: ToolRuntime[AgentRuntimeContext]
    ) -> Command:
        """读取本人草稿箱中的最新草稿并选中它。"""
        draft = await load_draft(business, runtime.context, draft_id)
        return show_draft(runtime, draft)

    def show_draft(runtime: ToolRuntime[AgentRuntimeContext], draft: TaskDraftView) -> Command:
        data = {
            **draft_lock(draft),
            **editable_fields(draft),
            "routeHintAvailable": bool(draft.route_hint),
        }
        viewed = runtime.context.viewed
        if viewed.draft_id == draft.id and viewed.draft_version != draft.draft_version:
            data.update(
                code="RESOURCE_CONFLICT", message="草稿已更新，请核对最新内容后决定是否继续修改"
            )
        if parallel_drafts(runtime):
            return tool_result(runtime, data)
        return reference(runtime, required(draft.id), data)

    @tool
    async def save_task_draft(
        fields: DraftFields,
        runtime: ToolRuntime[AgentRuntimeContext],
        draft_id: PositiveId | None = None,
    ) -> Command:
        """保存本次提供的字段。指定草稿或当前草稿存在时更新，否则创建草稿。"""
        if parallel_drafts(runtime):
            raise invalid("请单独提交一次草稿修改")
        draft_id = draft_target(runtime.context, draft_id, runtime.state.get("active_draft_id"))
        values = {}
        draft = None
        if draft_id is not None:
            draft = await load_draft(business, runtime.context, draft_id)
            viewed = runtime.context.viewed
            version = None
            if viewed.draft_id == draft_id:
                version = viewed.draft_version
            elif runtime.state.get("active_draft_id") == draft_id:
                version = runtime.state.get("active_draft_version")
            if version != draft.draft_version:
                return show_draft(runtime, draft)
            values = editable_fields(draft)
            values.update(project(draft, "routeHint"))
        values.update(fields.patch())
        body = SaveTaskDraftRequest.from_dict({k: v for k, v in values.items() if v is not None})
        if draft is None:
            saved = await business.call(
                runtime.context,
                create_task_draft.asyncio_detailed(client=business.client, body=body),
            )
        else:
            try:
                saved = await business.call(
                    runtime.context,
                    update_task_draft.asyncio_detailed(
                        client=business.client,
                        draft_id=required(draft.id),
                        draft_version=draft.draft_version,
                        body=body,
                    ),
                )
            except BusinessApiError as exc:
                if exc.http_status != 409:
                    raise
                latest = await load_draft(business, runtime.context, required(draft.id))
                return show_draft(runtime, latest)
        return reference(runtime, required(saved.id), draft_lock(saved))

    def finish_draft(
        runtime: ToolRuntime[AgentRuntimeContext], draft_id: int, result: dict
    ) -> Command:
        if runtime.state.get("active_draft_id") == draft_id:
            return reference(runtime, None, result)
        return tool_result(runtime, result)

    @tool
    async def publish_task(
        runtime: ToolRuntime[AgentRuntimeContext], draft_id: PositiveId | None = None
    ) -> Command:
        """审批后发布选定草稿。"""
        draft = runtime.context.approved_draft
        assert draft is not None
        draft_id = required(draft.id)
        body = CreateTaskRequest.from_dict(
            {**editable_fields(draft), **project(draft, "routeHint")}
        )
        published = await business.call(
            runtime.context,
            publish_task_draft.asyncio_detailed(
                client=business.client,
                draft_id=draft_id,
                draft_version=draft.draft_version,
                body=body,
            ),
        )
        return finish_draft(
            runtime,
            draft_id,
            project(
                published,
                "id",
                "status",
                "title",
                "termsVersion",
                "rewardType",
                "rewardAmount",
            ),
        )

    @tool
    async def delete_task_draft(
        draft_id: PositiveId, runtime: ToolRuntime[AgentRuntimeContext]
    ) -> Command:
        """在用户审批后删除本人草稿箱中的指定草稿。"""
        draft = runtime.context.approved_draft
        assert draft is not None
        await business.call(
            runtime.context,
            delete_draft_api.asyncio_detailed(
                client=business.client,
                draft_id=draft_id,
                draft_version=draft.draft_version,
            ),
            optional=True,
        )
        return finish_draft(runtime, draft_id, {"id": draft_id, "deleted": True})

    async def owned_task(context: AgentRuntimeContext, task_id: int) -> TaskDetailView:
        task = await load_task(business, context, task_id)
        if task.requester_id != context.user_id:
            raise BusinessApiError(AgentErrorCode.ACCESS_DENIED, "仅发布者可操作本人任务")
        return task

    async def prepare_edit(context: AgentRuntimeContext, state: dict, args: dict) -> PreparedWrite:
        task = await owned_task(context, args["task_id"])
        if task.status != TaskDetailViewStatus.OPEN or task.candidate_count:
            raise invalid("仅招募中且无有效申请的任务可修改，请查看最新任务")
        patch = DraftFields.model_validate(args["fields"]).patch()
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
                **{k: v for k, v in fields.items() if v is not None},
            },
            terms_notice(context, task) + notice,
        )

    @tool
    async def edit_task(
        task_id: PositiveId, fields: DraftFields, runtime: ToolRuntime[AgentRuntimeContext]
    ) -> Command:
        """审批后修改本人招募中的任务，fields 仅传本次修改，不更改报酬类型或金额。"""
        locked = runtime.state["pending_approval"]["locked_params"]
        task = await load_task(business, runtime.context, task_id)
        if task.terms_version != locked["termsVersion"]:
            raise BusinessApiError(AgentErrorCode.APPROVAL_STALE, "任务约定已更新，请重新核对")
        body = {key: value for key, value in locked.items() if key != "taskId"}
        if task.route_hint:
            body["routeHint"] = task.route_hint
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
    async def copy_task_to_draft(
        task_id: PositiveId, runtime: ToolRuntime[AgentRuntimeContext]
    ) -> Command:
        """用户明确要求另存草稿时复制本人已结束的任务，重新填写期限和私密提示，发布须另行确认。"""
        if parallel_drafts(runtime):
            raise invalid("请单独提交一次草稿修改")
        task = await owned_task(runtime.context, task_id)
        if task.status not in {
            TaskDetailViewStatus.REJECTED,
            TaskDetailViewStatus.CANCELLED,
            TaskDetailViewStatus.COMPLETED,
        }:
            raise invalid("请从已驳回、已取消或已完成的任务复制需求")
        draft = await copy_draft(runtime.context, task)
        return reference(
            runtime, required(draft.id), {**draft_lock(draft), **editable_fields(draft)}
        )

    async def prepare_cancel(
        context: AgentRuntimeContext, state: dict, args: dict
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
                **project(task, "status", "termsVersion", "candidateCount"),
            },
            risk,
        )

    @tool
    async def cancel_task(
        task_id: PositiveId,
        runtime: ToolRuntime[AgentRuntimeContext],
        prefill_new_draft: StrictBool = False,
    ) -> Command:
        """审批后取消本人待审或招募中的任务，可将原字段预填为新草稿。"""
        context = runtime.context
        locked = runtime.state["pending_approval"]["locked_params"]
        task = await load_task(business, context, task_id)
        current = project(task, "status", "termsVersion", "candidateCount")
        if any(
            current.get(key) != locked.get(key)
            for key in ("status", "termsVersion", "candidateCount")
        ):
            raise BusinessApiError(
                AgentErrorCode.APPROVAL_STALE, "任务或申请已更新，请重新确认取消"
            )
        await business.call(
            context,
            cancel_task_api.asyncio_detailed(client=business.client, task_id=task_id),
            optional=True,
        )
        outcome: dict[str, Any] = {"taskId": task_id, "status": TaskStatus.CANCELLED}
        updates: dict[str, Any] = {"pending_approval": None}
        if prefill_new_draft:
            try:
                require_verified(context)
                draft = await copy_draft(context, task)
                draft_id = required(draft.id)
                outcome["draftId"] = draft_id
                updates["active_draft_id"] = draft_id
                updates["active_draft_version"] = draft.draft_version
            except BusinessApiError as exc:
                outcome["prefillError"] = exc.code
        return tool_result(runtime, outcome, **updates)

    return [
        BusinessTool(get_my_account_overview),
        BusinessTool(list_my_task_drafts, verified_only=True),
        BusinessTool(search_open_tasks),
        BusinessTool(get_task_draft, verified_only=True),
        BusinessTool(save_task_draft, verified_only=True),
        BusinessTool(delete_task_draft, prep_delete, verified_only=True, restore=restore_draft),
        BusinessTool(publish_task, prep_publish, verified_only=True, restore=restore_draft),
        BusinessTool(cancel_task, prepare_cancel),
        BusinessTool(edit_task, prepare_edit, verified_only=True),
        BusinessTool(copy_task_to_draft, verified_only=True),
    ]
