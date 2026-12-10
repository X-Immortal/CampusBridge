from enum import StrEnum


class ReviewTicketViewStatus(StrEnum):
    APPROVED = "APPROVED"
    CANCELLED = "CANCELLED"
    PENDING = "PENDING"
    REJECTED = "REJECTED"

    def __str__(self) -> str:
        return str(self.value)
