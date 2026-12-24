from datetime import datetime
from zoneinfo import ZoneInfo

from pydantic import JsonValue, StrictBool, StrictInt, field_serializer
from pydantic.alias_generators import to_camel

from campusbridge_agent.clients.business_api import BusinessApi, required
from campusbridge_agent.clients.generated.api.tasks import get_task_draft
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
from campusbridge_agent.clients.generated.models.task_detail_view import TaskDetailView
from campusbridge_agent.clients.generated.models.task_draft_view import TaskDraftView
from campusbridge_agent.runtime import AgentRuntimeContext
from campusbridge_agent.schemas import ApiInput, Deadline


def business_time(value: datetime) -> datetime:
    return value.astimezone(ZoneInfo("Asia/Shanghai")).replace(tzinfo=None, microsecond=0)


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

    def patch(self) -> dict[str, JsonValue]:
        return self.model_dump(mode="json", by_alias=True, exclude_unset=True)


def editable_fields(draft: TaskDraftView | TaskDetailView) -> dict[str, JsonValue]:
    data = draft.to_dict()
    return {key: data[key] for name in DraftFields.model_fields if (key := to_camel(name)) in data}


async def load_draft(
    business: BusinessApi, context: AgentRuntimeContext, draft_id: int
) -> TaskDraftView:
    return await business.call(
        context, get_task_draft.asyncio_detailed(client=business.client, draft_id=draft_id)
    )


def draft_lock(draft: TaskDraftView) -> dict[str, JsonValue]:
    return {
        "draftId": required(draft.id),
        "draftVersion": draft.draft_version,
        "draftUpdatedAt": required(draft.updated_at).isoformat(),
    }
