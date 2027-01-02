from enum import StrEnum


class MessagePostType(StrEnum):
    POST = "post"

    def __str__(self) -> str:
        return str(self.value)
