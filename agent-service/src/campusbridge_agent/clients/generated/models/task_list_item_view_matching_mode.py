from enum import StrEnum


class TaskListItemViewMatchingMode(StrEnum):
    APPLICATION = "APPLICATION"
    DIRECT_ACCEPT = "DIRECT_ACCEPT"

    def __str__(self) -> str:
        return str(self.value)
