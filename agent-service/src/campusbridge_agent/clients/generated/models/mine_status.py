from enum import StrEnum


class MineStatus(StrEnum):
    DISMISSED = "DISMISSED"
    PENDING = "PENDING"
    PUNISHED = "PUNISHED"

    def __str__(self) -> str:
        return str(self.value)
