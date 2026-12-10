from enum import StrEnum


class ListMyPostsStatus(StrEnum):
    CLOSED = "CLOSED"
    DELETED = "DELETED"
    HIDDEN = "HIDDEN"
    PENDING_REVIEW = "PENDING_REVIEW"
    PUBLISHED = "PUBLISHED"
    REJECTED = "REJECTED"

    def __str__(self) -> str:
        return str(self.value)
