from enum import StrEnum


class GroupsStatus(StrEnum):
    DISMISSED = "DISMISSED"
    PENDING = "PENDING"
    PUNISHED = "PUNISHED"

    def __str__(self) -> str:
        return str(self.value)
