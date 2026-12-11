from enum import StrEnum


class ListMyRepliedPostsStatus(StrEnum):
    CLOSED = "CLOSED"
    DELETED = "DELETED"
    HIDDEN = "HIDDEN"
    PENDING_REVIEW = "PENDING_REVIEW"
    PUBLISHED = "PUBLISHED"
    REJECTED = "REJECTED"

    def __str__(self) -> str:
        return str(self.value)
