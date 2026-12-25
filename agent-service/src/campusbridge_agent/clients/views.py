"""Public business projections shared by tools and A2UI."""

from datetime import datetime

from pydantic import StrictBool, StrictFloat, StrictInt, field_validator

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
from campusbridge_agent.clients.generated.types import UNSET
from campusbridge_agent.schemas import ApiInput, JsonObject, PositiveId


class BusinessView(ApiInput):
    @classmethod
    def project(cls, record: object) -> JsonObject:
        """Read only declared attributes from a generated client record."""
        view = cls.model_validate(record, from_attributes=True)
        return view.model_dump(mode="json", by_alias=True, exclude_none=True)

    @field_validator("*", mode="before")
    @classmethod
    def client_value(cls, value: object) -> object:
        if value is UNSET:
            return None
        return value.isoformat() if isinstance(value, datetime) else value


class Applicant(BusinessView):
    application_id: PositiveId
    applicant_id: PositiveId | None = None
    message: str | None = None
    status: TaskCandidateViewStatus | None = None
    created_at: str | None = None
    nickname: str | None = None
    campus: TaskCandidateViewCampus | None = None
    avatar_url: str | None = None
    verified: StrictBool | None = None
    completed_count: StrictInt | None = None
    positive_rate: StrictFloat | None = None
    review_count: StrictInt | None = None


class ProofSummary(BusinessView):
    id: PositiveId
    task_id: PositiveId | None = None
    delivery_deadline: str | None = None
    submitted_at: str | None = None
    rejected_at: str | None = None
    reject_reason: str | None = None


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
    status: TaskDetailViewStatus | Binding | None = None
    delivery_deadline: str | Binding | None = None


class TaskBrief(TaskFields[None], BusinessView):
    id: PositiveId | None = None
    title: str
    delivery_location: str | None = None
    requires_proof: StrictBool | None = None


class TaskSummary(TaskBrief):
    candidate_count: StrictInt | None = None
    rejection_reason: str | None = None
    cancellation_reason: TaskDetailViewCancellationReason | None = None
    description: str | None = None
    completion_standard: str | None = None
    requester_id: PositiveId | None = None
    requester_name: str | None = None
    provider_id: PositiveId | None = None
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


class ReviewSummary(ReviewStats[None], BusinessView):
    """Public review statistics returned by the account and user tools."""
