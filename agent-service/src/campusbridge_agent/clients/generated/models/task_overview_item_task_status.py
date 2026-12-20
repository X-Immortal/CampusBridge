from enum import StrEnum


class TaskOverviewItemTaskStatus(StrEnum):
    CANCELLED = "CANCELLED"
    COMPLETED = "COMPLETED"
    DISPUTED = "DISPUTED"
    IN_PROGRESS = "IN_PROGRESS"
    OPEN = "OPEN"
    PENDING_CONFIRMATION = "PENDING_CONFIRMATION"
    PENDING_REVIEW = "PENDING_REVIEW"
    REJECTED = "REJECTED"

    def __str__(self) -> str:
        return str(self.value)
