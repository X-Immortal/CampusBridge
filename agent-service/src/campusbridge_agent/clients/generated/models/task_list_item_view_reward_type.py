from enum import StrEnum


class TaskListItemViewRewardType(StrEnum):
    FREE = "FREE"
    OFFLINE = "OFFLINE"
    ONLINE = "ONLINE"

    def __str__(self) -> str:
        return str(self.value)
