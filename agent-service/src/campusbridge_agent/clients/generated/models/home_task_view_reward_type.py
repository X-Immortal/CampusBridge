from enum import StrEnum


class HomeTaskViewRewardType(StrEnum):
    FREE = "FREE"
    OFFLINE = "OFFLINE"
    ONLINE = "ONLINE"

    def __str__(self) -> str:
        return str(self.value)
