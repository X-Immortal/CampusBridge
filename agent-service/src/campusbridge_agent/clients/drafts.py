from datetime import datetime

from pydantic import StrictBool, StrictInt, field_serializer, field_validator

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
from campusbridge_agent.schemas import BUSINESS_ZONE, ApiInput, Deadline, JsonObject, business_time


class TaskOptions(ApiInput):
    matching_mode: MatchingMode | None = None
    delivery_location: str | None = None
    reward_amount: StrictInt | None = None
    reward_description: str | None = None
    route_hint: str | None = None

    @field_serializer(
        "deadline", "delivery_deadline", check_fields=False, when_used="json-unless-none"
    )
    def serialize_deadline(self, value: datetime) -> str:
        return business_time(value).isoformat()

    def request_fields(self) -> JsonObject:
        return self.model_dump(mode="json", by_alias=True, exclude_none=True)


class TaskContent(TaskOptions):
    category: Category
    title: str
    description: str
    campus: CreateTaskRequestCampus
    location: str
    deadline: Deadline
    delivery_deadline: Deadline
    reward_type: RewardType
    completion_standard: str
    requires_proof: StrictBool


class DraftFields(TaskOptions):
    category: Category | None = None
    title: str | None = None
    description: str | None = None
    campus: CreateTaskRequestCampus | None = None
    location: str | None = None
    deadline: Deadline | None = None
    delivery_deadline: Deadline | None = None
    reward_type: RewardType | None = None
    completion_standard: str | None = None
    requires_proof: StrictBool | None = None


class BusinessDraftFields(DraftFields):
    @field_validator("deadline", "delivery_deadline", mode="before")
    @classmethod
    def local_business_time(cls, value: object) -> object:
        # Draft reads use local wall time. The tool input still requires an offset.
        if isinstance(value, str):
            parsed = datetime.fromisoformat(value)
            return parsed if parsed.tzinfo else parsed.replace(tzinfo=BUSINESS_ZONE)
        return value
