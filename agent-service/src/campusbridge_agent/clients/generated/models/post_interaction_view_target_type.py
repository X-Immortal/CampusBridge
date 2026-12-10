from enum import StrEnum


class PostInteractionViewTargetType(StrEnum):
    POST = "POST"
    REPLY = "REPLY"

    def __str__(self) -> str:
        return str(self.value)
