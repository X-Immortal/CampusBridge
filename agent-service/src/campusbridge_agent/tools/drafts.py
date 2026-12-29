from langchain.tools import tool
from langchain_core.messages import ToolMessage

from campusbridge_agent.clients.business_api import BusinessApi, required
from campusbridge_agent.clients.drafts import DraftFields, TaskContent
from campusbridge_agent.clients.generated.api.tasks import (
    create_task,
    create_task_draft,
    page_task_drafts,
    publish_task_draft,
    update_task_draft,
)
from campusbridge_agent.clients.generated.api.tasks import delete_task_draft as delete_draft_api
from campusbridge_agent.clients.generated.api.tasks import get_task_draft as get_draft_api
from campusbridge_agent.clients.generated.models.create_task_request import CreateTaskRequest
from campusbridge_agent.clients.generated.models.page_task_drafts_sort_by import (
    PageTaskDraftsSortBy,
)
from campusbridge_agent.clients.generated.models.save_task_draft_request import SaveTaskDraftRequest
from campusbridge_agent.clients.generated.models.task_draft_view import TaskDraftView
from campusbridge_agent.clients.generated.types import UNSET
from campusbridge_agent.clients.views import TaskBrief
from campusbridge_agent.schemas import Page, PositiveId, Size
from campusbridge_agent.tools.common import (
    BusinessRuntime,
    BusinessTool,
    ToolData,
    invalid,
    json_fields,
    paged,
    tool_result,
)


def draft_view(draft: TaskDraftView) -> ToolData:
    return json_fields(
        draft_id=required(draft.id),
        draft_version=draft.draft_version,
        updated_at=draft.updated_at,
        title=draft.title,
        category=draft.category,
        matching_mode=draft.matching_mode,
        description=draft.description,
        campus=draft.campus,
        location=draft.location,
        delivery_location=draft.delivery_location,
        route_hint=draft.route_hint,
        deadline=draft.deadline,
        delivery_deadline=draft.delivery_deadline,
        reward_type=draft.reward_type,
        reward_amount=draft.reward_amount,
        reward_description=draft.reward_description,
        completion_standard=draft.completion_standard,
        requires_proof=draft.requires_proof,
    )


def draft_tools(business: BusinessApi) -> list[BusinessTool]:
    @tool
    async def list_my_task_drafts(
        runtime: BusinessRuntime,
        keyword: str | None = None,
        sort_by: PageTaskDraftsSortBy | None = None,
        page: Page = 1,
        size: Size = 5,
    ) -> ToolMessage:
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
    async def get_task_draft(draft_id: PositiveId, runtime: BusinessRuntime) -> ToolMessage:
        """按编号读取本人草稿的全部内容和版本。"""
        draft = await business.call(
            runtime.context,
            get_draft_api.asyncio_detailed(client=business.client, draft_id=draft_id),
        )
        return tool_result(runtime, draft_view(draft))

    @tool
    async def save_task_draft(
        fields: DraftFields,
        runtime: BusinessRuntime,
        draft_id: PositiveId | None = None,
        draft_version: PositiveId | None = None,
    ) -> ToolMessage:
        """新草稿可只填已知内容。替换已有草稿时，传编号、所见版本和要保留的全部字段。"""
        body = SaveTaskDraftRequest.from_dict(fields.request_fields())
        if draft_id is None and draft_version is None:
            operation = create_task_draft.asyncio_detailed(client=business.client, body=body)
        elif draft_id is not None and draft_version is not None:
            operation = update_task_draft.asyncio_detailed(
                client=business.client, draft_id=draft_id, draft_version=draft_version, body=body
            )
        else:
            raise invalid("修改草稿须同时提供 draft_id 和 draft_version")
        saved = await business.call(runtime.context, operation)
        return tool_result(runtime, draft_view(saved))

    @tool
    async def publish_task(
        fields: TaskContent,
        runtime: BusinessRuntime,
        draft_id: PositiveId | None = None,
        draft_version: PositiveId | None = None,
    ) -> ToolMessage:
        """提交完整内容直接发布新任务。从草稿发布时另传草稿编号和所见版本，成功后移除该草稿。"""
        body = CreateTaskRequest.from_dict(fields.request_fields())
        if draft_id is None and draft_version is None:
            operation = create_task.asyncio_detailed(client=business.client, body=body)
        elif draft_id is not None and draft_version is not None:
            operation = publish_task_draft.asyncio_detailed(
                client=business.client, draft_id=draft_id, draft_version=draft_version, body=body
            )
        else:
            raise invalid("从草稿发布须同时提供 draft_id 和 draft_version")
        published = await business.call(runtime.context, operation)
        return tool_result(runtime, TaskBrief.project(published))

    @tool
    async def delete_task_draft(
        draft_id: PositiveId, draft_version: PositiveId, runtime: BusinessRuntime
    ) -> ToolMessage:
        """按草稿编号和所见版本删除本人草稿。"""
        await business.call(
            runtime.context,
            delete_draft_api.asyncio_detailed(
                client=business.client, draft_id=draft_id, draft_version=draft_version
            ),
            optional=True,
        )
        return tool_result(runtime, {"draftId": draft_id, "deleted": True})

    return [
        BusinessTool(list_my_task_drafts, verified_only=True),
        BusinessTool(get_task_draft, verified_only=True),
        BusinessTool(save_task_draft, verified_only=True),
        BusinessTool(delete_task_draft, verified_only=True),
        BusinessTool(publish_task, verified_only=True),
    ]
