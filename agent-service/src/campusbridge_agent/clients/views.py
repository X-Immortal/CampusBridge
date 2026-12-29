"""Account-visible business projections shared by tools and A2UI."""

from datetime import datetime

from pydantic import StrictBool, StrictFloat, StrictInt, field_validator

from campusbridge_agent.clients.business_api import or_else, required
from campusbridge_agent.clients.generated.models.applied_task_view import AppliedTaskView
from campusbridge_agent.clients.generated.models.completion_proof_view import CompletionProofView
from campusbridge_agent.clients.generated.models.completion_submission_view import (
    CompletionSubmissionView,
)
from campusbridge_agent.clients.generated.models.review_summary import (
    ReviewSummary as ReviewSummaryRecord,
)
from campusbridge_agent.clients.generated.models.task_candidate_view import TaskCandidateView
from campusbridge_agent.clients.generated.models.task_candidate_view_campus import (
    TaskCandidateViewCampus,
)
from campusbridge_agent.clients.generated.models.task_candidate_view_status import (
    TaskCandidateViewStatus,
)
from campusbridge_agent.clients.generated.models.task_detail_view import TaskDetailView
from campusbridge_agent.clients.generated.models.task_detail_view_campus import TaskDetailViewCampus
from campusbridge_agent.clients.generated.models.task_detail_view_cancellation_reason import (
    TaskDetailViewCancellationReason,
)
from campusbridge_agent.clients.generated.models.task_detail_view_category import (
    TaskDetailViewCategory,
)
from campusbridge_agent.clients.generated.models.task_detail_view_escrow_status import (
    TaskDetailViewEscrowStatus,
)
from campusbridge_agent.clients.generated.models.task_detail_view_matching_mode import (
    TaskDetailViewMatchingMode,
)
from campusbridge_agent.clients.generated.models.task_detail_view_my_role import (
    TaskDetailViewMyRole,
)
from campusbridge_agent.clients.generated.models.task_detail_view_reward_type import (
    TaskDetailViewRewardType,
)
from campusbridge_agent.clients.generated.models.task_detail_view_status import TaskDetailViewStatus
from campusbridge_agent.clients.generated.models.task_list_item_view import TaskListItemView
from campusbridge_agent.clients.generated.models.task_reputation import TaskReputation
from campusbridge_agent.clients.generated.models.task_view import TaskView
from campusbridge_agent.clients.generated.types import UNSET
from campusbridge_agent.schemas import ApiInput, JsonObject, PositiveId, business_timestamp


class BusinessView[Record](ApiInput):
    @classmethod
    def project(cls, record: Record) -> JsonObject:
        """Read only declared attributes from a generated client record."""
        return cls.model_validate(record, from_attributes=True).payload()

    def payload(self) -> JsonObject:
        return self.model_dump(mode="json", by_alias=True, exclude_none=True)

    @field_validator("*", mode="before")
    @classmethod
    def client_value(cls, value: object) -> object:
        if value is UNSET:
            return None
        return business_timestamp(value) if isinstance(value, datetime) else value


class ReputationFields(ApiInput):
    verified: StrictBool | None = None
    completed_count: StrictInt | None = None
    positive_rate: StrictFloat | None = None
    review_count: StrictInt | None = None


class ParticipantReputation(ReputationFields, BusinessView[TaskReputation]):
    user_id: PositiveId | None = None


class Applicant(ReputationFields, BusinessView[TaskCandidateView]):
    application_id: PositiveId
    applicant_id: PositiveId | None = None
    message: str | None = None
    status: TaskCandidateViewStatus | None = None
    created_at: str | None = None
    nickname: str | None = None
    campus: TaskCandidateViewCampus | None = None
    avatar_url: str | None = None


class ProofSummary(BusinessView[CompletionProofView]):
    id: PositiveId
    task_id: PositiveId | None = None
    delivery_deadline: str | None = None
    description: str | None = None
    submitted_at: str | None = None
    rejected_at: str | None = None
    reject_reason: str | None = None
    attachment_count: StrictInt | None = None

    @classmethod
    def from_submission(cls, submission: CompletionSubmissionView) -> JsonObject:
        summary = cls.model_validate(required(submission.proof), from_attributes=True)
        summary.attachment_count = len(or_else(submission.attachments, []))
        return summary.payload()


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


type TaskRecord = TaskListItemView | TaskDetailView | AppliedTaskView | TaskView


class TaskHeader(TaskProgress[None], BusinessView[TaskRecord]):
    id: PositiveId | None = None
    title: str


class TaskParticipants(ApiInput):
    requester_id: PositiveId | None = None
    provider_id: PositiveId | None = None


class FulfillmentSummary(TaskHeader, TaskParticipants):
    accepted_at: str | None = None


class TaskBrief(TaskHeader, TaskFields[None]):
    delivery_location: str | None = None
    requires_proof: StrictBool | None = None


class TaskSummary(TaskBrief, TaskParticipants):
    candidate_count: StrictInt | None = None
    rejection_reason: str | None = None
    cancellation_reason: TaskDetailViewCancellationReason | None = None
    description: str | None = None
    completion_standard: str | None = None
    requester_name: str | None = None
    provider_name: str | None = None
    created_at: str | None = None


class TaskDetails(TaskSummary):
    route_hint: str | None = None
    escrow_status: TaskDetailViewEscrowStatus | None = None
    auto_confirm_at: str | None = None
    cancellation_at: str | None = None
    my_role: TaskDetailViewMyRole | None = None
    requester_reputation: ParticipantReputation | None = None
    provider_reputation: ParticipantReputation | None = None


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


class ReviewSummary(ReviewStats[None], BusinessView[ReviewSummaryRecord]):
    """Public review statistics returned by the account and user tools."""
