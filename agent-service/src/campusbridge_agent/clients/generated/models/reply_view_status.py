from enum import StrEnum


class ReplyViewStatus(StrEnum):
    DELETED = "DELETED"
    HIDDEN = "HIDDEN"
    PUBLISHED = "PUBLISHED"

    def __str__(self) -> str:
        return str(self.value)
