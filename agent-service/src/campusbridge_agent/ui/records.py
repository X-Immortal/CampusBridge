from datetime import datetime
from enum import StrEnum

from pydantic import StrictBool, StrictFloat, StrictInt, TypeAdapter, field_validator

from campusbridge_agent.clients.drafts import BUSINESS_ZONE, DraftFields
from campusbridge_agent.clients.generated.models.task_candidate_view_campus import (
    TaskCandidateViewCampus,
)
from campusbridge_agent.clients.generated.models.task_candidate_view_status import (
    TaskCandidateViewStatus,
)
from campusbridge_agent.clients.generated.models.task_detail_view_campus import TaskDetailViewCampus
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
from campusbridge_agent.schemas import ApiModel, PositiveId

TASK_ENUMS: dict[str, type[StrEnum]] = {
    "status": TaskDetailViewStatus,
    "category": TaskDetailViewCategory,
    "campus": TaskDetailViewCampus,
    "matchingMode": TaskDetailViewMatchingMode,
    "rewardType": TaskDetailViewRewardType,
}


class DraftEditorFields(DraftFields):
    @field_validator("deadline", "delivery_deadline", mode="before")
    @classmethod
    def local_business_time(cls, value: object) -> object:
        # Draft reads use local wall time. The tool input still requires an offset.
        if isinstance(value, str):
            parsed = datetime.fromisoformat(value)
            return parsed if parsed.tzinfo else parsed.replace(tzinfo=BUSINESS_ZONE)
        return value


class Applicant(ApiModel):
    application_id: PositiveId
    applicant_id: PositiveId | None = None
    nickname: str | None = None
    verified: StrictBool | None = None
    status: TaskCandidateViewStatus | None = None
    campus: TaskCandidateViewCampus | None = None
    message: str | None = None
    completed_count: StrictInt | None = None
    review_count: StrictInt | None = None
    positive_rate: StrictFloat | None = None


APPLICANTS = TypeAdapter(list[Applicant])
