from enum import StrEnum


class PostInteractionViewType(StrEnum):
    LIKE = "LIKE"
    MARK = "MARK"

    def __str__(self) -> str:
        return str(self.value)
