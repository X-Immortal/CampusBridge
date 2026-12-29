from datetime import datetime
from zoneinfo import ZoneInfo

from pydantic import StrictBool, StrictInt, field_serializer, field_validator
from pydantic.alias_generators import to_camel

from campusbridge_agent.clients.business_api import BusinessApi, WriteNotSent, required
from campusbridge_agent.clients.generated.api.tasks import (
    create_task_draft,
    get_task_draft,
    update_task_draft,
)
from campusbridge_agent.clients.generated.models.create_task_request_campus import (
    CreateTaskRequestCampus,
)
from campusbridge_agent.clients.generated.models.create_task_request_category import (
    CreateTaskRequestCategory as Category,
)
from campusbridge_agent.clients.generated.models.create_task_request_matching_mode import (
    CreateTaskRequestMatchingMode as MatchingMode,
)
from campusbridge_agent.clients.generated.models.create_task_request_reward_type import (
    CreateTaskRequestRewardType as RewardType,
)
from campusbridge_agent.clients.generated.models.save_task_draft_request import SaveTaskDraftRequest
from campusbridge_agent.clients.generated.models.task_detail_view import TaskDetailView
from campusbridge_agent.clients.generated.models.task_draft_view import TaskDraftView
from campusbridge_agent.errors import AgentErrorCode, BusinessApiError
from campusbridge_agent.runtime import AgentRuntimeContext
from campusbridge_agent.schemas import ApiInput, ApprovalReference, Deadline, JsonObject, PositiveId

BUSINESS_ZONE = ZoneInfo("Asia/Shanghai")


def business_time(value: datetime) -> datetime:
    return value.astimezone(BUSINESS_ZONE).replace(tzinfo=None, microsecond=0)


class DraftFields(ApiInput):
    category: Category | None = None
    matching_mode: MatchingMode | None = None
    title: str | None = None
    description: str | None = None
    campus: CreateTaskRequestCampus | None = None
    location: str | None = None
    delivery_location: str | None = None
    deadline: Deadline | None = None
    delivery_deadline: Deadline | None = None
    reward_type: RewardType | None = None
    reward_amount: StrictInt | None = None
    reward_description: str | None = None
    completion_standard: str | None = None
    requires_proof: StrictBool | None = None

    @field_serializer("deadline", "delivery_deadline", when_used="json-unless-none")
    def serialize_deadline(self, value: datetime) -> str:
        return business_time(value).isoformat()

    def patch(self) -> JsonObject:
        return self.model_dump(mode="json", by_alias=True, exclude_unset=True)


class BusinessDraftFields(DraftFields):
    @field_validator("deadline", "delivery_deadline", mode="before")
    @classmethod
    def local_business_time(cls, value: object) -> object:
        # Draft reads use local wall time. The tool input still requires an offset.
        if isinstance(value, str):
            parsed = datetime.fromisoformat(value)
            return parsed if parsed.tzinfo else parsed.replace(tzinfo=BUSINESS_ZONE)
        return value


def editable_fields(draft: TaskDraftView | TaskDetailView) -> JsonObject:
    data = draft.to_dict()
    return {key: data[key] for name in DraftFields.model_fields if (key := to_camel(name)) in data}


async def load_draft(
    business: BusinessApi, context: AgentRuntimeContext, draft_id: int
) -> TaskDraftView:
    return await business.read_record(
        context, get_task_draft.asyncio_detailed(client=business.client, draft_id=draft_id)
    )


class DraftReference(ApprovalReference):
    draft_id: PositiveId
    draft_version: PositiveId
    draft_updated_at: str


def draft_reference(draft: TaskDraftView) -> DraftReference:
    return DraftReference(
        draft_id=required(draft.id),
        draft_version=draft.draft_version,
        draft_updated_at=required(draft.updated_at).isoformat(),
    )


async def save_draft(
    business: BusinessApi,
    context: AgentRuntimeContext,
    body: SaveTaskDraftRequest,
    draft: TaskDraftView | None = None,
) -> TaskDraftView:
    if draft is not None:
        return await business.call(
            context,
            update_task_draft.asyncio_detailed(
                client=business.client,
                draft_id=required(draft.id),
                draft_version=draft.draft_version,
                body=body,
            ),
        )

    if context.run.draft_creation_uncertain:
        raise WriteNotSent(
            AgentErrorCode.WRITE_ALREADY_ATTEMPTED,
            "草稿创建结果不明，请先核对草稿箱，再决定是否新建",
        )
    try:
        return await business.call(
            context, create_task_draft.asyncio_detailed(client=business.client, body=body)
        )
    except BusinessApiError as exc:
        if exc.http_status >= 500 and not isinstance(exc, WriteNotSent):
            context.run.draft_creation_uncertain = True
        raise
