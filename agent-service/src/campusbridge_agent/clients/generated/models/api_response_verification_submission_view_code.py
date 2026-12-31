from enum import StrEnum


class ApiResponseVerificationSubmissionViewCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
