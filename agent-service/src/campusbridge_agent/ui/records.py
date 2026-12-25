from datetime import datetime
from typing import Self

from pydantic import StrictInt, field_validator, model_validator

from campusbridge_agent.clients.drafts import BUSINESS_ZONE, DraftFields
from campusbridge_agent.clients.views import ProofSummary, TaskSummary
from campusbridge_agent.schemas import PositiveId


class DraftEditorFields(DraftFields):
    @field_validator("deadline", "delivery_deadline", mode="before")
    @classmethod
    def local_business_time(cls, value: object) -> object:
        # Draft reads use local wall time. The tool input still requires an offset.
        if isinstance(value, str):
            parsed = datetime.fromisoformat(value)
            return parsed if parsed.tzinfo else parsed.replace(tzinfo=BUSINESS_ZONE)
        return value


class LatestProof(ProofSummary):
    attachment_count: StrictInt | None = None


class TaskListItem(TaskSummary):
    task_id: PositiveId | None = None
    accepted_at: str | None = None

    @model_validator(mode="after")
    def task_reference(self) -> Self:
        # Business list results use id and component rows may use taskId.
        if self.id is None and self.task_id is None:
            raise ValueError("Missing task list identifier")
        if self.id is not None and self.task_id not in (None, self.id):
            raise ValueError("Inconsistent task list identifiers")
        return self
