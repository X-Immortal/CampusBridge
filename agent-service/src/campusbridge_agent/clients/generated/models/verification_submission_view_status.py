from enum import StrEnum


class VerificationSubmissionViewStatus(StrEnum):
    PENDING = "PENDING"
    REJECTED = "REJECTED"
    VERIFIED = "VERIFIED"

    def __str__(self) -> str:
        return str(self.value)
