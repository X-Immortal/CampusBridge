from enum import StrEnum


class ApiResponseVerificationCancelledViewCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
