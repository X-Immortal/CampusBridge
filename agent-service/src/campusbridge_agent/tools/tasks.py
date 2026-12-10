import asyncio
from datetime import UTC, datetime
from typing import Annotated, Any

from langchain.tools import ToolRuntime, tool
from langchain_core.tools import BaseTool
from langgraph.types import Command
from pydantic import Field

from campusbridge_agent.auth import AgentRuntimeContext
from campusbridge_agent.clients.business_api import BusinessApi, BusinessApiError, or_else, required
from campusbridge_agent.clients.generated.api.points import account
from campusbridge_agent.clients.generated.api.tasks import (
    cancel_task as cancel_task_api,
)
from campusbridge_agent.clients.generated.api.tasks import (
    create_task,
    get_task_detail,
    list_task_drafts,
    list_tasks,
    publish_task_draft,
)
from campusbridge_agent.clients.generated.api.users import get_my_profile
from campusbridge_agent.clients.generated.api.verifications import get_my_verification
from campusbridge_agent.clients.generated.models.create_task_request import CreateTaskRequest
from campusbridge_agent.clients.generated.models.list_tasks_category import ListTasksCategory
from campusbridge_agent.clients.generated.models.list_tasks_reward_type import ListTasksRewardType
from campusbridge_agent.clients.generated.models.list_tasks_sort_by import ListTasksSortBy
from campusbridge_agent.clients.generated.models.task_list_item_view_status import (
    TaskListItemViewStatus as TaskStatus,
)
from campusbridge_agent.clients.generated.types import UNSET, Unset
from campusbridge_agent.errors import AgentErrorCode
from campusbridge_agent.memory.draft_sync import (
    Category,
    DraftFields,
    DraftSyncError,
    DraftSyncService,
    RewardType,
    current_draft,
    draft_state_update,
    local_deadline,
    parse_timestamp,
)
from campusbridge_agent.tools.common import Preflight, PreparedWrite, clipped, project, tool_result

PositiveId = Annotated[int, Field(gt=0, lt=2**63, strict=True)]
Page = Annotated[int, Field(ge=1, le=100_000)]
Size = Annotated[int, Field(ge=1, le=10)]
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
    "deadline",
    "status",
)


async def task_fields_for_publish(
    business: BusinessApi,
    context: AgentRuntimeContext,
    fields: DraftFields,
) -> dict:
    if missing := fields.missing():
        raise BusinessApiError(
            AgentErrorCode.VALIDATION_FAILED,
            "请先补齐任务必填字段",
            [{"field": key, "message": "必填"} for key in missing],
        )
    if fields.deadline is not None and fields.deadline <= datetime.now(UTC):
        raise BusinessApiError(AgentErrorCode.TASK_DEADLINE_EXPIRED, "请填写未来的招募截止时间")
    if fields.reward_type == RewardType.ONLINE and fields.reward_amount is not None:
        balance = await business.call(account.asyncio_detailed, context)
        if required(balance.balance) < fields.reward_amount:
            raise BusinessApiError(
                AgentErrorCode.INSUFFICIENT_POINTS, "当前可用积分不足以冻结线上报酬"
            )
    return fields.for_publish()


def task_tools(
    business: BusinessApi, sync: DraftSyncService
) -> tuple[list[BaseTool], dict[str, Preflight]]:
    async def prep_publish(
        context: AgentRuntimeContext, state: dict[str, Any], args: dict[str, Any]
    ) -> PreparedWrite:
        if not context.verified:
            raise BusinessApiError(AgentErrorCode.ACCESS_DENIED, "请先完成校园实名认证")
        active = current_draft(state)
        draft_id = args.get("draft_id") or (active.draft_id if active else None)
        patch = DraftFields.model_validate(args.get("fields") or {}).wire(patch=True)
        updated_at = None
        if draft_id is not None:
            draft = await sync.load(context, draft_id, state.get("state_version", 0))
            base = draft.fields.wire()
            updated_at = draft.wire()["draftUpdatedAt"]
        else:
            base = active.fields.wire() if active else {}
        fields = await task_fields_for_publish(
            business,
            context,
            DraftFields.model_validate({**base, **patch}),
        )
        risk = "正式任务提交后内容固定。"
        if fields["rewardType"] == RewardType.ONLINE:
            risk += f"通过或进入待审时冻结 {fields['rewardAmount']} 积分。"
        return PreparedWrite(
            "发布任务",
            {"draft_id": draft_id, "fields": fields, "draft_updated_at": updated_at},
            {"draftId": draft_id, **fields},
            risk,
        )

    async def prep_cancel(
        context: AgentRuntimeContext, state: dict[str, Any], args: dict[str, Any]
    ) -> PreparedWrite:
        target = await business.call(
            get_task_detail.asyncio_detailed, context, task_id=args["task_id"]
        )
        if target.requester_id != context.user_id:
            raise BusinessApiError(AgentErrorCode.ACCESS_DENIED, "只有发布者可以取消任务")
        if target.status not in {TaskStatus.PENDING_REVIEW, TaskStatus.OPEN}:
            raise BusinessApiError(
                AgentErrorCode.TASK_STATE_CONFLICT, "待审核或招募中的任务才能取消"
            )
        prefill = args.get("prefill_new_draft", False)
        return PreparedWrite(
            "取消任务",
            {**args, "fields": DraftFields.from_business(target).wire() if prefill else None},
            {
                "taskId": args["task_id"],
                "title": or_else(target.title, None),
                "prefillNewDraft": prefill,
            },
            "取消后关闭当前招募或审核，已冻结的托管积分退回发布者。",
        )

    @tool
    async def get_my_account_overview(runtime: ToolRuntime[AgentRuntimeContext]) -> dict[str, Any]:
        """读取本人当前账户、实名状态、信用和积分签到情况。"""
        context = runtime.context
        profile, points, verification = await asyncio.gather(
            business.call(get_my_profile.asyncio_detailed, context),
            business.call(account.asyncio_detailed, context),
            business.call(get_my_verification.asyncio_detailed, context, optional=True),
        )
        return clipped(
            {
                **project(profile, "nickname", "campus", "creditScore", "creditLevel", "verified"),
                **project(points, "balance", "frozenBalance", "checkedInToday"),
                "verification": project(verification, "status", "rejectReason"),
            }
        )

    @tool
    async def list_my_task_drafts(
        runtime: ToolRuntime[AgentRuntimeContext],
    ) -> list[dict[str, Any]]:
        """列出本人草稿箱的最近草稿摘要。"""
        if not runtime.context.verified:
            raise BusinessApiError(AgentErrorCode.ACCESS_DENIED, "请先完成校园实名认证")
        drafts = await business.call(list_task_drafts.asyncio_detailed, runtime.context)
        return [
            {"draftId": required(draft.id), **project(draft, "title", "category", "updatedAt")}
            for draft in drafts[:10]
        ]

    @tool
    async def search_open_tasks(
        runtime: ToolRuntime[AgentRuntimeContext],
        keyword: str | None = None,
        category: Category | None = None,
        campus: str | None = None,
        reward_type: RewardType | None = None,
        requires_proof: bool | None = None,
        sort_by: ListTasksSortBy = ListTasksSortBy.CREATED_AT_DESC,
        page: Page = 1,
        size: Size = 10,
    ) -> dict[str, Any]:
        """按关键词、品类、校区、报酬和凭证要求搜索未过招募截止时间的公开任务。"""
        response = await business.call(
            list_tasks.asyncio_detailed,
            runtime.context,
            keyword=keyword or UNSET,
            category=ListTasksCategory(category) if category else UNSET,
            campus=campus or UNSET,
            reward_type=ListTasksRewardType(reward_type) if reward_type else UNSET,
            requires_proof=requires_proof if requires_proof is not None else UNSET,
            sort_by=sort_by,
            page=page,
            size=size,
        )
        return clipped(
            {
                **project(response, "total", "page", "size", "hasMore"),
                "items": [
                    project(item, *CARD_FIELDS)
                    for item in or_else(response.items, [])[:size]
                    if item.status == TaskStatus.OPEN
                    and not isinstance(item.deadline, Unset)
                    and parse_timestamp(item.deadline) > datetime.now(UTC)
                ],
            }
        )

    @tool
    async def sync_task_draft(
        fields: DraftFields,
        runtime: ToolRuntime[AgentRuntimeContext],
        draft_id: PositiveId | None = None,
    ) -> Command:
        """保存本人草稿中的本次字段变更，未实名时保留当前会话预览。"""
        current = current_draft(runtime.state)
        version = runtime.state.get("state_version", 0)
        context = runtime.context
        try:
            draft = await sync.sync(context, current, fields, version, draft_id=draft_id)
        except DraftSyncError as exc:
            if exc.draft:
                await sync.update_catalog(context, exc.draft)
            return tool_result(
                runtime,
                {"code": exc.code, "message": exc.message, "errors": exc.errors},
                **(draft_state_update(exc.draft) if exc.draft else {}),
            )
        await sync.update_catalog(context, draft)
        return tool_result(
            runtime,
            {
                "draft": draft.wire(),
                "message": "已同步草稿箱" if draft.persisted else "通过校园实名认证后可同步草稿箱",
            },
            **draft_state_update(draft),
        )

    @tool
    async def publish_task(
        runtime: ToolRuntime[AgentRuntimeContext],
        draft_id: PositiveId | None = None,
        fields: DraftFields | None = None,
    ) -> Command:
        """审批后以锁定字段发布当前任务草稿，或以完整任务字段创建新任务。"""
        locked = runtime.state["pending_approval"]["locked_params"]
        context = runtime.context
        body = CreateTaskRequest.from_dict(local_deadline(locked["fields"]))
        if locked["draft_id"] is not None:
            draft = await sync.load(
                context, locked["draft_id"], runtime.state.get("state_version", 0)
            )
            if draft.wire()["draftUpdatedAt"] != locked["draft_updated_at"]:
                raise BusinessApiError(
                    AgentErrorCode.DRAFT_VERSION_CONFLICT, "草稿箱中的任务草稿已更新"
                )
            published = await business.call(
                publish_task_draft.asyncio_detailed,
                context,
                draft_id=locked["draft_id"],
                body=body,
            )
        else:
            published = await business.call(create_task.asyncio_detailed, context, body=body)
        updates: dict[str, Any] = {"pending_approval": None}
        if current := current_draft(runtime.state):
            if current.draft_id == locked["draft_id"]:
                await sync.update_catalog(context, None)
                updates.update(
                    active_draft=None, state_version=runtime.state.get("state_version", 0) + 1
                )
        return tool_result(runtime, project(published, "id", "status", "title"), **updates)

    @tool
    async def cancel_task(
        task_id: PositiveId,
        runtime: ToolRuntime[AgentRuntimeContext],
        prefill_new_draft: bool = False,
    ) -> Command:
        """审批后取消本人待审或招募中的任务，可将原字段预填为新草稿。"""
        context = runtime.context
        locked = runtime.state["pending_approval"]["locked_params"]
        await business.call(
            cancel_task_api.asyncio_detailed, context, task_id=task_id, optional=True
        )
        outcome: dict[str, Any] = {"taskId": task_id, "status": TaskStatus.CANCELLED}
        updates: dict[str, Any] = {"pending_approval": None}
        if prefill_new_draft:
            try:
                draft = await sync.sync(
                    context,
                    None,
                    DraftFields.model_validate(locked["fields"]),
                    runtime.state.get("state_version", 0),
                )
                await sync.update_catalog(context, draft)
                outcome["draftId"] = draft.draft_id
                updates.update(draft_state_update(draft))
            except BusinessApiError as exc:
                outcome["prefillError"] = exc.code
        return tool_result(runtime, outcome, **updates)

    return (
        [
            get_my_account_overview,
            list_my_task_drafts,
            search_open_tasks,
            sync_task_draft,
            publish_task,
            cancel_task,
        ],
        {"publish_task": prep_publish, "cancel_task": prep_cancel},
    )
