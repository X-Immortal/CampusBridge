from typing import Self

from pydantic import StrictInt, model_validator

from campusbridge_agent.clients.views import ProofSummary, TaskSummary
from campusbridge_agent.schemas import PositiveId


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
