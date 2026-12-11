from enum import StrEnum


class ReportsTargetType(StrEnum):
    MESSAGE = "MESSAGE"
    POST = "POST"
    REPLY = "REPLY"
    TASK = "TASK"
    USER = "USER"

    def __str__(self) -> str:
        return str(self.value)
