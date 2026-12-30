"""Data displayed by CampusBridge's native A2UI components."""

from datetime import datetime

from pydantic import StrictBool, StrictFloat, StrictInt, field_serializer, field_validator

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
from campusbridge_agent.clients.generated.models.task_candidate_view_campus import (
    TaskCandidateViewCampus,
)
from campusbridge_agent.clients.generated.models.task_candidate_view_status import (
    TaskCandidateViewStatus,
)
from campusbridge_agent.clients.generated.models.task_detail_view_campus import TaskDetailViewCampus
from campusbridge_agent.clients.generated.models.task_detail_view_cancellation_reason import (
    TaskDetailViewCancellationReason,
)
from campusbridge_agent.clients.generated.models.task_detail_view_category import (
    TaskDetailViewCategory,
)
from campusbridge_agent.clients.generated.models.task_detail_view_matching_mode import (
    TaskDetailViewMatchingMode,
)
from campusbridge_agent.clients.generated.models.task_detail_view_reward_type import (
    TaskDetailViewRewardType,
)
from campusbridge_agent.clients.generated.models.task_detail_view_status import TaskDetailViewStatus
from campusbridge_agent.schemas import BUSINESS_ZONE, ApiInput, Deadline, PositiveId, business_time


class BusinessDraftFields(ApiInput):
    matching_mode: MatchingMode | None = None
    delivery_location: str | None = None
    reward_amount: StrictInt | None = None
    reward_description: str | None = None
    route_hint: str | None = None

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

    @field_serializer(
        "deadline", "delivery_deadline", check_fields=False, when_used="json-unless-none"
    )
    def serialize_deadline(self, value: datetime) -> str:
        return business_time(value).isoformat()

    @field_validator("deadline", "delivery_deadline", mode="before")
    @classmethod
    def local_business_time(cls, value: object) -> object:
        # Draft reads use local wall time. The tool input still requires an offset.
        if isinstance(value, str):
            parsed = datetime.fromisoformat(value)
            return parsed if parsed.tzinfo else parsed.replace(tzinfo=BUSINESS_ZONE)
        return value


class Applicant(ApiInput):
    verified: StrictBool | None = None
    completed_count: StrictInt | None = None
    positive_rate: StrictFloat | None = None
    review_count: StrictInt | None = None

    application_id: PositiveId
    applicant_id: PositiveId | None = None
    message: str | None = None
    status: TaskCandidateViewStatus | None = None
    created_at: str | None = None
    nickname: str | None = None
    campus: TaskCandidateViewCampus | None = None
    avatar_url: str | None = None


class ProofSummary(ApiInput):
    id: PositiveId
    task_id: PositiveId | None = None
    delivery_deadline: str | None = None
    description: str | None = None
    submitted_at: str | None = None
    rejected_at: str | None = None
    reject_reason: str | None = None
    attachment_count: StrictInt | None = None


class TaskFields[Binding](ApiInput):
    """Only component properties can refer to a path in the A2UI data model."""

    terms_version: PositiveId | Binding | None = None
    category: TaskDetailViewCategory | Binding | None = None
    matching_mode: TaskDetailViewMatchingMode | Binding | None = None
    reward_type: TaskDetailViewRewardType | Binding | None = None
    reward_amount: StrictInt | Binding | None = None
    reward_description: str | Binding | None = None
    campus: TaskDetailViewCampus | Binding | None = None
    location: str | Binding | None = None
    deadline: str | Binding | None = None


class TaskProgress[Binding](ApiInput):
    status: TaskDetailViewStatus | Binding | None = None
    delivery_deadline: str | Binding | None = None


class TaskSummary(TaskProgress[None], TaskFields[None]):
    id: PositiveId | None = None
    title: str
    requester_id: PositiveId | None = None
    provider_id: PositiveId | None = None
    accepted_at: str | None = None
    delivery_location: str | None = None
    requires_proof: StrictBool | None = None
    candidate_count: StrictInt | None = None
    rejection_reason: str | None = None
    cancellation_reason: TaskDetailViewCancellationReason | None = None
    description: str | None = None
    completion_standard: str | None = None
    requester_name: str | None = None
    provider_name: str | None = None
    created_at: str | None = None


class ReviewStats[Binding](ApiInput):
    requester_breach_count: StrictInt | Binding | None = None
    provider_breach_count: StrictInt | Binding | None = None
    requester_review_count: StrictInt | Binding | None = None
    provider_review_count: StrictInt | Binding | None = None
    average_rating: StrictFloat | Binding | None = None
    requester_completed_count: StrictInt | Binding | None = None
    provider_completed_count: StrictInt | Binding | None = None
    requester_positive_rate: StrictFloat | Binding | None = None
    provider_positive_rate: StrictFloat | Binding | None = None
