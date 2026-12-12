from enum import StrEnum


class AuthorReviewViewStatus(StrEnum):
    APPROVED = "APPROVED"
    CANCELLED = "CANCELLED"
    PENDING = "PENDING"
    REJECTED = "REJECTED"

    def __str__(self) -> str:
        return str(self.value)
