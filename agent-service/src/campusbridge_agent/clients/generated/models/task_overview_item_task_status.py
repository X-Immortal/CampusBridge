from enum import StrEnum


class TaskOverviewItemTaskStatus(StrEnum):
    CANCELLED = "CANCELLED"
    COMPLETED = "COMPLETED"
    IN_PROGRESS = "IN_PROGRESS"
    OPEN = "OPEN"
    PENDING_REVIEW = "PENDING_REVIEW"
    REJECTED = "REJECTED"
    TERMINATED = "TERMINATED"

    def __str__(self) -> str:
        return str(self.value)
