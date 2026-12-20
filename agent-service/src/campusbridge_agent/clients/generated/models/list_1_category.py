from enum import StrEnum


class List1Category(StrEnum):
    SOCIAL = "SOCIAL"
    SYSTEM = "SYSTEM"
    TASK = "TASK"

    def __str__(self) -> str:
        return str(self.value)
