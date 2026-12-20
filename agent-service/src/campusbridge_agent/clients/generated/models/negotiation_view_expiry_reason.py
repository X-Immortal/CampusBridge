from enum import StrEnum


class NegotiationViewExpiryReason(StrEnum):
    CANCELLED = "CANCELLED"
    DISPUTED = "DISPUTED"
    SUBMITTED = "SUBMITTED"
    TIMEOUT = "TIMEOUT"

    def __str__(self) -> str:
        return str(self.value)
