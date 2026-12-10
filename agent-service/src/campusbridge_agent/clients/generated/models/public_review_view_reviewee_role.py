from enum import StrEnum


class PublicReviewViewRevieweeRole(StrEnum):
    PROVIDER = "PROVIDER"
    REQUESTER = "REQUESTER"

    def __str__(self) -> str:
        return str(self.value)
