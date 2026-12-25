from datetime import datetime
from enum import StrEnum

from pydantic import TypeAdapter, field_validator

from campusbridge_agent.clients.drafts import BUSINESS_ZONE, DraftFields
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
from campusbridge_agent.clients.views import Applicant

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


APPLICANTS = TypeAdapter(list[Applicant])
