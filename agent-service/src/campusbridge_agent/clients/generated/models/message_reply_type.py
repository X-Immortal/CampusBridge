from enum import StrEnum


class MessageReplyType(StrEnum):
    REPLY = "reply"

    def __str__(self) -> str:
        return str(self.value)
