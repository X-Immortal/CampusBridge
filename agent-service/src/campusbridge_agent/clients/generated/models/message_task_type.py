from enum import StrEnum


class MessageTaskType(StrEnum):
    TASK = "task"

    def __str__(self) -> str:
        return str(self.value)
