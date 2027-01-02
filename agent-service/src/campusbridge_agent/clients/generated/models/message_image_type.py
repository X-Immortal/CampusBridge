from enum import StrEnum


class MessageImageType(StrEnum):
    IMAGE = "image"

    def __str__(self) -> str:
        return str(self.value)
