from enum import StrEnum


class ContentItemViewItemType(StrEnum):
    POST = "POST"
    TASK = "TASK"

    def __str__(self) -> str:
        return str(self.value)
