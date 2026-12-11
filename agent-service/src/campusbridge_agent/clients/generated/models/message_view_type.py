from enum import StrEnum


class MessageViewType(StrEnum):
    IMAGE = "IMAGE"
    TEXT = "TEXT"

    def __str__(self) -> str:
        return str(self.value)
