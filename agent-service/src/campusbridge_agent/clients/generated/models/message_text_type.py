from enum import StrEnum


class MessageTextType(StrEnum):
    TEXT = "text"

    def __str__(self) -> str:
        return str(self.value)
