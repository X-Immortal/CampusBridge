from enum import StrEnum


class ApiResponseVerificationReviewViewCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
