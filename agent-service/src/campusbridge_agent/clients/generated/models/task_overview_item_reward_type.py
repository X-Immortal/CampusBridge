from enum import StrEnum


class TaskOverviewItemRewardType(StrEnum):
    FREE = "FREE"
    OFFLINE = "OFFLINE"
    ONLINE = "ONLINE"

    def __str__(self) -> str:
        return str(self.value)
