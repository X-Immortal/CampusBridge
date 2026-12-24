import asyncio
from typing import Any
from zoneinfo import ZoneInfo

from langchain.tools import ToolRuntime, tool
from langchain_core.tools import BaseTool
from langgraph.types import Command

from campusbridge_agent.auth import AgentRuntimeContext
from campusbridge_agent.clients.business_api import BusinessApi, BusinessApiError, required
from campusbridge_agent.clients.drafts import (
    Category,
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
    get_task_detail,
    list_tasks,
    page_task_drafts,
    publish_task_draft,
    update_task_draft,
)
from campusbridge_agent.clients.generated.api.tasks import delete_task_draft as delete_draft_api
from campusbridge_agent.clients.generated.api.users import get_my_profile
from campusbridge_agent.clients.generated.api.verifications import get_my_verification
from campusbridge_agent.clients.generated.models.list_tasks_campus import ListTasksCampus
from campusbridge_agent.clients.generated.models.list_tasks_category import ListTasksCategory
from campusbridge_agent.clients.generated.models.list_tasks_reward_type import ListTasksRewardType
from campusbridge_agent.clients.generated.models.list_tasks_sort_by import ListTasksSortBy
from campusbridge_agent.clients.generated.models.page_task_drafts_sort_by import (
    PageTaskDraftsSortBy,
)
from campusbridge_agent.clients.generated.models.save_task_draft_request import SaveTaskDraftRequest
from campusbridge_agent.clients.generated.models.task_list_item_view_status import (
    TaskListItemViewStatus as TaskStatus,
)
from campusbridge_agent.clients.generated.types import UNSET
from campusbridge_agent.errors import AgentErrorCode
from campusbridge_agent.memory.threads import Threads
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


def task_tools(
    business: BusinessApi, threads: Threads
) -> tuple[list[BaseTool], dict[str, Preflight]]:
    async def prepare_draft(
        context: AgentRuntimeContext, state: dict, args: dict, *, publish: bool
    ) -> PreparedWrite:
        draft_id = args.get("draft_id") or state.get("active_draft_id")
        if draft_id is None:
            raise BusinessApiError(AgentErrorCode.VALIDATION_FAILED, "请先选择草稿")
        locked = draft_lock(await load_draft(business, context, draft_id))
        return PreparedWrite(
            "发布任务" if publish else "删除草稿",
            locked,
            "正式发布时会冻结线上报酬。" if publish else "草稿会从个人草稿箱移除。",
        )

    async def prep_publish(context: AgentRuntimeContext, state: dict, args: dict) -> PreparedWrite:
        return await prepare_draft(context, state, args, publish=True)

    async def prep_delete(context: AgentRuntimeContext, state: dict, args: dict) -> PreparedWrite:
        return await prepare_draft(context, state, args, publish=False)

    async def reference(
        runtime: ToolRuntime[AgentRuntimeContext], draft_id: int | None, result: dict
    ) -> Command:
        await threads.set_active_draft(runtime.context, draft_id)
        return tool_result(runtime, result, active_draft_id=draft_id)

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
            page_task_drafts.asyncio_detailed,
            runtime.context,
            keyword=keyword or UNSET,
            sort_by=sort_by or UNSET,
            page=page,
            size=size,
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
        category: Category | None = None,
        campus: ListTasksCampus | None = None,
        reward_type: RewardType | None = None,
        sort_by: ListTasksSortBy = ListTasksSortBy.CREATED_AT_DESC,
        page: Page = 1,
        size: Size = 5,
    ) -> dict[str, Any]:
        """按关键词、品类、校区和报酬搜索未过招募截止时间的公开任务。"""
        response = await business.call(
            list_tasks.asyncio_detailed,
            runtime.context,
            keyword=keyword or UNSET,
            category=ListTasksCategory(category) if category else UNSET,
            campus=campus or UNSET,
            reward_type=ListTasksRewardType(reward_type) if reward_type else UNSET,
            sort_by=sort_by,
            page=page,
            size=size,
        )
        return paged(response, lambda item: project(item, *CARD_FIELDS), size=size)

    @tool
    async def get_task_draft(
        draft_id: PositiveId, runtime: ToolRuntime[AgentRuntimeContext]
    ) -> Command:
        """读取本人草稿箱中的最新草稿并选中它。"""
        draft = await load_draft(business, runtime.context, draft_id)
        return await reference(runtime, draft_id, {**draft_lock(draft), **editable_fields(draft)})

    @tool
    async def save_task_draft(
        fields: DraftFields,
        runtime: ToolRuntime[AgentRuntimeContext],
        draft_id: PositiveId | None = None,
    ) -> Command:
        """保存本次提供的字段。指定草稿或当前草稿存在时更新，否则创建草稿。"""
        draft_id = draft_id or runtime.state.get("active_draft_id")
        values = {}
        draft = None
        if draft_id is not None:
            draft = await load_draft(business, runtime.context, draft_id)
            values = editable_fields(draft)
            values.update(project(draft, "routeHint"))
        patch = fields.model_dump(mode="json", by_alias=True, exclude_unset=True)
        for key, time in (
            ("deadline", fields.deadline),
            ("deliveryDeadline", fields.delivery_deadline),
        ):
            if time:
                patch[key] = (
                    time.astimezone(ZoneInfo("Asia/Shanghai")).replace(tzinfo=None).isoformat()
                )
        values.update(patch)
        body = SaveTaskDraftRequest.from_dict({k: v for k, v in values.items() if v is not None})
        if draft is None:
            saved = await business.call(
                create_task_draft.asyncio_detailed, runtime.context, body=body
            )
        else:
            saved = await business.call(
                update_task_draft.asyncio_detailed,
                runtime.context,
                draft_id=required(draft.id),
                draft_version=draft.draft_version,
                body=body,
            )
        return await reference(runtime, required(saved.id), draft_lock(saved))

    async def finish_draft(
        runtime: ToolRuntime[AgentRuntimeContext], draft_id: int, result: dict
    ) -> Command:
        if runtime.state.get("active_draft_id") == draft_id:
            return await reference(runtime, None, result)
        return tool_result(runtime, result)

    @tool
    async def publish_task(
        runtime: ToolRuntime[AgentRuntimeContext], draft_id: PositiveId | None = None
    ) -> Command:
        """审批后发布选定草稿。"""
        locked = runtime.state["pending_approval"]["locked_params"]
        fields = runtime.context.approved_draft_fields
        assert fields is not None
        # The 1.0 publish endpoint validates even an incomplete saved draft.
        body = SaveTaskDraftRequest.from_dict(fields)
        published = await business.call(
            publish_task_draft.asyncio_detailed,
            runtime.context,
            draft_id=locked["draftId"],
            draft_version=locked["draftVersion"],
            body=body,
        )
        return await finish_draft(
            runtime, locked["draftId"], project(published, "id", "status", "title")
        )

    @tool
    async def delete_task_draft(
        draft_id: PositiveId, runtime: ToolRuntime[AgentRuntimeContext]
    ) -> Command:
        """在用户审批后删除本人草稿箱中的指定草稿。"""
        await business.call(
            delete_draft_api.asyncio_detailed,
            runtime.context,
            draft_id=draft_id,
            draft_version=runtime.state["pending_approval"]["locked_params"]["draftVersion"],
            optional=True,
        )
        return await finish_draft(runtime, draft_id, {"id": draft_id, "deleted": True})

    @tool
    async def cancel_task(
        task_id: PositiveId,
        runtime: ToolRuntime[AgentRuntimeContext],
        prefill_new_draft: bool = False,
    ) -> Command:
        """审批后取消本人待审或招募中的任务，可将原字段预填为新草稿。"""
        context = runtime.context
        await business.call(
            cancel_task_api.asyncio_detailed, context, task_id=task_id, optional=True
        )
        outcome: dict[str, Any] = {"taskId": task_id, "status": TaskStatus.CANCELLED}
        updates: dict[str, Any] = {"pending_approval": None}
        if prefill_new_draft:
            try:
                task = await business.call(
                    get_task_detail.asyncio_detailed, context, task_id=task_id
                )
                draft = await business.call(
                    create_task_draft.asyncio_detailed,
                    context,
                    body=SaveTaskDraftRequest.from_dict(editable_fields(task)),
                )
                draft_id = required(draft.id)
                await threads.set_active_draft(context, draft_id)
                outcome["draftId"] = draft_id
                updates["active_draft_id"] = draft_id
            except BusinessApiError as exc:
                outcome["prefillError"] = exc.code
        return tool_result(runtime, outcome, **updates)

    return (
        [
            get_my_account_overview,
            list_my_task_drafts,
            search_open_tasks,
            get_task_draft,
            save_task_draft,
            delete_task_draft,
            publish_task,
            cancel_task,
        ],
        {
            "publish_task": prep_publish,
            "delete_task_draft": prep_delete,
            "cancel_task": confirm(
                "取消任务", "取消后关闭招募或审核，已冻结的托管积分退回发布者。"
            ),
        },
    )
