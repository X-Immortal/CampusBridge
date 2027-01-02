from enum import StrEnum


class MessageUploadType(StrEnum):
    IMAGE = "image"

    def __str__(self) -> str:
        return str(self.value)
