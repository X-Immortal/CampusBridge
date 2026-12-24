from dataclasses import replace
from typing import Any

import attrs
from langchain.tools import ToolRuntime, tool
from langchain_core.messages import AIMessage
from langgraph.types import Command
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
from campusbridge_agent.clients.generated.api.tasks import (
    create_task_draft,
    page_task_drafts,
    publish_task_draft,
    update_task_draft,
)
from campusbridge_agent.clients.generated.api.tasks import delete_task_draft as delete_draft_api
from campusbridge_agent.clients.generated.models.create_task_request import CreateTaskRequest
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
from campusbridge_agent.schemas import ApprovalParams, Page, PositiveId, Size
from campusbridge_agent.tools.common import (
    BusinessTool,
    PreparedWrite,
    invalid,
    paged,
    project,
    tool_result,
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


def select_draft(
    runtime: ToolRuntime[AgentRuntimeContext], draft: TaskDraftView, result: dict[str, Any]
) -> Command:
    return tool_result(
        runtime,
        result,
        active_draft_id=required(draft.id),
        active_draft_version=draft.draft_version,
    )


def draft_tools(business: BusinessApi) -> list[BusinessTool]:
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
        return select_draft(runtime, draft, data)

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
        return select_draft(runtime, saved, draft_lock(saved))

    def finish_draft(
        runtime: ToolRuntime[AgentRuntimeContext], draft_id: int, result: dict
    ) -> Command:
        if runtime.state.get("active_draft_id") == draft_id:
            return tool_result(runtime, result, active_draft_id=None, active_draft_version=None)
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

    return [
        BusinessTool(list_my_task_drafts, verified_only=True),
        BusinessTool(get_task_draft, verified_only=True),
        BusinessTool(save_task_draft, verified_only=True),
        BusinessTool(delete_task_draft, prep_delete, verified_only=True, restore=restore_draft),
        BusinessTool(publish_task, prep_publish, verified_only=True, restore=restore_draft),
    ]
