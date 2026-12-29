from dataclasses import replace
from functools import partial

import attrs
from langchain.tools import tool
from langgraph.types import Command
from pydantic import StrictBool
from pydantic.alias_generators import to_camel

from campusbridge_agent.clients.business_api import BusinessApi, BusinessApiError, required
from campusbridge_agent.clients.drafts import (
    DraftFields,
    DraftReference,
    RewardType,
    draft_reference,
    editable_fields,
    load_draft,
    save_draft,
)
from campusbridge_agent.clients.generated.api.tasks import delete_task_draft as delete_draft_api
from campusbridge_agent.clients.generated.api.tasks import (
    page_task_drafts,
    publish_task_draft,
)
from campusbridge_agent.clients.generated.models.create_task_request import CreateTaskRequest
from campusbridge_agent.clients.generated.models.error_response_code import ErrorResponseCode
from campusbridge_agent.clients.generated.models.page_task_drafts_sort_by import (
    PageTaskDraftsSortBy,
)
from campusbridge_agent.clients.generated.models.save_task_draft_request import SaveTaskDraftRequest
from campusbridge_agent.clients.generated.models.task_draft_view import TaskDraftView
from campusbridge_agent.clients.generated.models.task_draft_view_reward_type import (
    TaskDraftViewRewardType,
)
from campusbridge_agent.clients.generated.types import UNSET
from campusbridge_agent.errors import AgentErrorCode
from campusbridge_agent.runtime import AgentRuntimeContext
from campusbridge_agent.schemas import JsonObject, Page, PositiveId, Size
from campusbridge_agent.tools.common import (
    BusinessTool,
    PreparedWrite,
    ToolData,
    invalid,
    json_fields,
    paged,
    tool_result,
)
from campusbridge_agent.tools.state import (
    BusinessRuntime,
    ToolState,
    parallel_calls,
)


def require_publish_fields(fields: ToolData) -> None:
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


def select_draft(runtime: BusinessRuntime, draft: TaskDraftView, result: ToolData) -> Command[str]:
    # Comparisons and independent edits return every result without selecting an
    # arbitrary last draft. Only a single target updates the conversational default.
    if parallel_calls(
        runtime,
        {
            "get_task_draft",
            "save_task_draft",
            "copy_task_to_draft",
            "cancel_task",
            "publish_task",
            "delete_task_draft",
        },
    ):
        return tool_result(runtime, result)
    return tool_result(
        runtime,
        result,
        active_draft_id=required(draft.id),
        active_draft_version=draft.draft_version,
    )


def draft_tools(business: BusinessApi) -> list[BusinessTool]:
    async def prepare_draft(
        context: AgentRuntimeContext, state: ToolState, *, publish: bool, draft_id: int | None
    ) -> PreparedWrite:
        draft_id = draft_id or state.get("active_draft_id")
        if draft_id is None:
            raise BusinessApiError(AgentErrorCode.VALIDATION_FAILED, "请先选择草稿")
        draft = await load_draft(business, context, draft_id)
        fields = editable_fields(draft)
        viewed = context.refs.viewed
        changed = viewed.draft_id == draft_id and viewed.draft_version != draft.draft_version
        if changed and viewed.draft_version and not context.settings.confirm_important_actions:
            raise invalid("草稿已更新，请重新读取当前版本")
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
            {**fields, "routeHintAvailable": bool(draft.route_hint)},
            risk,
            draft_reference(draft),
        )

    async def restore_draft(
        context: AgentRuntimeContext, locked: JsonObject
    ) -> AgentRuntimeContext | None:
        reference = DraftReference.model_validate(locked)
        try:
            draft = await load_draft(business, context, reference.draft_id)
        except BusinessApiError as exc:
            if exc.http_status == 404:
                return None
            raise
        if reference != draft_reference(draft):
            return None
        return replace(context, approved_draft=draft)

    @tool
    async def list_my_task_drafts(
        runtime: BusinessRuntime,
        keyword: str | None = None,
        sort_by: PageTaskDraftsSortBy | None = None,
        page: Page = 1,
        size: Size = 5,
    ) -> Command[str]:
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
        return tool_result(
            runtime,
            paged(
                drafts,
                lambda draft: {
                    "draftId": required(draft.id),
                    **json_fields(
                        title=draft.title,
                        category=draft.category,
                        updated_at=draft.updated_at,
                        draft_version=draft.draft_version,
                    ),
                },
                size=size,
            ),
        )

    @tool
    async def get_task_draft(draft_id: PositiveId, runtime: BusinessRuntime) -> Command[str]:
        """读取本人草稿箱中的最新草稿并选中它。"""
        draft = await load_draft(business, runtime.context, draft_id)
        return show_draft(runtime, draft)

    def show_draft(
        runtime: BusinessRuntime, draft: TaskDraftView, *, conflict: bool = False
    ) -> Command[str]:
        data = {
            **draft_reference(draft).payload(),
            **editable_fields(draft),
            "routeHintAvailable": bool(draft.route_hint),
        }
        viewed = runtime.context.refs.viewed
        if conflict or (
            viewed.draft_id == draft.id and viewed.draft_version != draft.draft_version
        ):
            data.update(
                code=ErrorResponseCode.RESOURCE_CONFLICT,
                message="草稿已更新，请核对最新内容后决定是否继续修改",
            )
        return select_draft(runtime, draft, data)

    @tool
    async def save_task_draft(
        fields: DraftFields,
        runtime: BusinessRuntime,
        draft_id: PositiveId | None = None,
        create_new: StrictBool = False,
    ) -> Command[str]:
        """保存草稿字段。默认更新指定或当前草稿，尚无草稿时新建。另存时传 create_new=true 和完整内容。"""
        if create_new and draft_id is not None:
            raise invalid("新建草稿时请省略草稿编号")
        if not create_new:
            draft_id = draft_id or runtime.state.get("active_draft_id")
        values = {}
        draft = None
        if draft_id is not None:
            draft = await load_draft(business, runtime.context, draft_id)
            viewed = runtime.context.refs.viewed
            version = None
            if viewed.draft_id == draft_id:
                version = viewed.draft_version
            elif runtime.state.get("active_draft_id") == draft_id:
                version = runtime.state.get("active_draft_version")
            if version != draft.draft_version:
                return show_draft(runtime, draft, conflict=True)
            values = editable_fields(draft)
            values.update(
                json_fields(
                    route_hint=draft.route_hint,
                )
            )
        values.update(fields.patch())
        body = SaveTaskDraftRequest.from_dict({k: v for k, v in values.items() if v is not None})
        try:
            saved = await save_draft(business, runtime.context, body, draft)
        except BusinessApiError as exc:
            if draft is None or exc.code != ErrorResponseCode.RESOURCE_CONFLICT:
                raise
            latest = await load_draft(business, runtime.context, required(draft.id))
            return show_draft(runtime, latest, conflict=True)
        return select_draft(runtime, saved, draft_reference(saved).payload())

    def finish_draft(runtime: BusinessRuntime, draft_id: int, result: ToolData) -> Command[str]:
        if runtime.state.get("active_draft_id") == draft_id:
            return tool_result(runtime, result, active_draft_id=None, active_draft_version=None)
        return tool_result(runtime, result)

    @tool
    async def publish_task(
        runtime: BusinessRuntime, draft_id: PositiveId | None = None
    ) -> Command[str]:
        """发布选定草稿。"""
        draft = runtime.context.approved_draft
        assert draft is not None
        draft_id = required(draft.id)
        body = CreateTaskRequest.from_dict(
            {
                **editable_fields(draft),
                **json_fields(
                    route_hint=draft.route_hint,
                ),
            }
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
            json_fields(
                id=published.id,
                status=published.status,
                title=published.title,
                terms_version=published.terms_version,
                reward_type=published.reward_type,
                reward_amount=published.reward_amount,
            ),
        )

    @tool
    async def delete_task_draft(draft_id: PositiveId, runtime: BusinessRuntime) -> Command[str]:
        """删除本人草稿箱中的指定草稿。"""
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

    return [
        BusinessTool(list_my_task_drafts, verified_only=True),
        BusinessTool(get_task_draft, verified_only=True),
        BusinessTool(save_task_draft, verified_only=True, direct_write="保存草稿"),
        BusinessTool(
            delete_task_draft,
            partial(prepare_draft, publish=False),
            verified_only=True,
            restore=restore_draft,
        ),
        BusinessTool(
            publish_task,
            partial(prepare_draft, publish=True),
            verified_only=True,
            restore=restore_draft,
        ),
    ]
