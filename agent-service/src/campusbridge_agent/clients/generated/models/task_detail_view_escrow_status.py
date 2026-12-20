from enum import StrEnum


class TaskDetailViewEscrowStatus(StrEnum):
    FROZEN = "FROZEN"
    REFUNDED = "REFUNDED"
    SETTLED = "SETTLED"

    def __str__(self) -> str:
        return str(self.value)
